package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AddItemRequest;
import dk.nuuday.smrbo.stock.model.item.AddItemResponse;
import dk.nuuday.smrbo.stock.model.item.AddNonSerialItemRequest;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.Item;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.ItemReservation;
import dk.nuuday.smrbo.stock.model.item.RemoveItem;
import dk.nuuday.smrbo.stock.model.item.RemoveItemsRequest;
import dk.nuuday.smrbo.stock.model.item.RemoveItemsResponse;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.item.ShipmentItemStatus;
import dk.nuuday.smrbo.stock.model.reservation.CreateSoftReservationRequest;
import dk.nuuday.smrbo.stock.model.reservation.ReservationType;
import dk.nuuday.smrbo.stock.model.reservations.Destination;
import dk.nuuday.smrbo.stock.model.reservations.HandleCancelReservationResponse;
import dk.nuuday.smrbo.stock.model.reservations.ListReservationsResponse;
import dk.nuuday.smrbo.stock.model.reservations.PrepareReservationResponse;
import dk.nuuday.smrbo.stock.model.reservations.PrepareReservationResult;
import dk.nuuday.smrbo.stock.model.reservations.StorePickupOrder;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.model.stock.StockReservationResponse;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemEventRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
@AutoConfigureObservability
class ReservationsControllerTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;
    @Autowired
    private StockItemRepository stockItemRepository;
    @Autowired
    private StockItemEventRepository stockItemEventRepository;

    @BeforeEach
    void beforeTests() {
        itemDetailsRepository.deleteAll();

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("600631")
            .description("iPhone 12 mini 64GB Red")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .build());

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("348180")
            .description("YouSee TV fjernbetjening 2297-1062 (MSTV)")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .build());
    }

    @DisplayName("Test get pending store pickups")
    @Test
    void testGetPendingStorePickups() throws IOException {

        mockGetStore(7859);
        mockGetCustomerShipments();
        mockGetCustomerShipment("4ef308e3-7d29-4323-a0ac-3982052b498a");
        mockGetCustomerShipment("4ef308e3-7d29-4323-a0ac-3982052b498aTEST");

        var itemDetail = ItemDetail.builder()
            .itemNumber("600681")
            .ean("5702015596319")
            .description("iPhone 14")
            .build();

        var stockItem = StockItem.builder()
            .itemNumber("600681")
            .storeId(7859)
            .status(StatusType.SELLABLE)
            .location(LocationType.IN_STORE)
            .currentValue(BigDecimal.ONE)
            .costPrice(BigDecimal.ONE)
            .added(LocalDateTime.now())
            .build();
        stockItemRepository.save(stockItem);

        itemDetailsRepository.save(itemDetail);

        var responseEntity = template.getForEntity("/v1/reservations?storeId=7859&status=CREATED&page=0&size=10&sortDirection=DESC", ListReservationsResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertThat(response).isNotNull();
        assertThat(response.getMessage()).isEqualTo("Listing store pickup orders");
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getStorePickupOrders()).isNotNull();

        assertThat(response.getPageNumber()).isZero();
        assertThat(response.getPageSize()).isEqualTo(10);
        assertThat(response.getTotalNumberOfPages()).isEqualTo(1);
        assertThat(response.getTotalNumberOfItems()).isEqualTo(1);

        assertThat(response.getStorePickupOrders()).hasSize(1);

        var order = response.getStorePickupOrders().get(0);

        assertThat(order.getOrderId()).isEqualTo("3cc39918-b8e5-4317-9ef5-5f6ed6fb4ea2");
        assertThat(order.getStatus()).isEqualTo(ShipmentItemStatus.CREATED);
        assertThat(order.getCustomerName()).isEqualTo("John Doe");
        assertThat(order.getCustomerEmail()).isEqualTo("john@domain.tld");
        assertThat(order.getCustomerMobileNumber()).isEqualTo("12345678");
        assertThat(order.getStoreName()).isEqualTo("YouSee Lyngby");
        assertThat(order.getStoreId()).isEqualTo(7859);
        assertThat(order.getTotalItemCount()).isEqualTo(1);

        var item = order.getItems().get(0);

        assertThat(item.getItemNumber()).isEqualTo("600681");
        assertThat(item.getEan()).isEqualTo("5702015596319");
        assertThat(item.getDescription()).isEqualTo("iPhone 14");
        assertThat(item.getQuantity()).isEqualTo(1);
        assertThat(item.getInStock()).isEqualTo(1);
        assertThat(order.getTotalInStockCount()).isEqualTo(1);
        assertThat(order.getTotalScannedCount()).isZero();

        var getUnknownResponseEntity = template.getForEntity("/v1/reservations/4ef308e3-7d29-4323-a0ac-3982052b498aTEST", StorePickupOrder.class);
        assertEquals(HttpStatus.NOT_FOUND, getUnknownResponseEntity.getStatusCode());

        var getResponseEntity = template.getForEntity("/v1/reservations/4ef308e3-7d29-4323-a0ac-3982052b498a", StorePickupOrder.class);
        assertEquals(HttpStatus.OK, getResponseEntity.getStatusCode());

        var getResponse = getResponseEntity.getBody();
        assertThat(getResponse).isNotNull();
        assertThat(getResponse.getOrderId()).isEqualTo("3cc39918-b8e5-4317-9ef5-5f6ed6fb4ea2");
        assertThat(getResponse.getStatus()).isEqualTo(ShipmentItemStatus.CREATED);
        assertThat(getResponse.getCustomerName()).isEqualTo("John Doe");
        assertThat(getResponse.getStoreId()).isEqualTo(7859);
        assertThat(getResponse.getTotalItemCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Click and collect response")
    void testClickAndCollectHandler() throws IOException {
        mockIrisItemGet("600631");
        mockIrisProductCatalogGet("600631");
        mockAnyFrontendNotification();
        mockGetStore(1234);
        mockGetStore(7859);
        mockGetStore(7878);
        mockGetCustomerShipment("a1d33ea5-5971-4452-80c1-0a3b4247cd86");

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("600631")
            .ean("5702015596319")
            .description("iPhone 12 mini 64GB Red")
            .itemSerialType(ItemDetailType.IMEI)
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .build());

        var addItemRequest = AddItemRequest.builder()
            .item(
                Item.builder()
                    .itemNumber("600631")
                    .serialDetail(
                        List.of(SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("358845026215232")
                            .build()))
                    .build())
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("699f9c89-2e63-421d-8292-d9c451ef0857")
            .storeId(1234)
            .build();

        var addItemResponseResponseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(addItemRequest), AddItemResponse.class);
        assertEquals(HttpStatus.OK, addItemResponseResponseEntity.getStatusCode());

        var addItemResponse = addItemResponseResponseEntity.getBody();
        assertThat(addItemResponse).isNotNull();
        assertThat(addItemResponse.getMessage()).isEqualTo("Item added to store");
        assertThat(addItemResponse.getResult()).isEqualTo(Result.SUCCESS);

        addItemRequest = AddItemRequest.builder()
            .item(
                Item.builder()
                    .itemNumber("600631")
                    .serialDetail(
                        List.of(SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("350693551443011")
                            .build()))
                    .build())
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("699f9c89-2e63-421d-8292-d9c451ef0857")
            .storeId(1234)
            .status(StatusType.DEMO)
            .build();

        addItemResponseResponseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(addItemRequest), AddItemResponse.class);
        assertEquals(HttpStatus.OK, addItemResponseResponseEntity.getStatusCode());

        addItemRequest = AddItemRequest.builder()
            .item(
                Item.builder()
                    .itemNumber("600631")
                    .serialDetail(
                        List.of(SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("869956001444671")
                            .build()))
                    .build())
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("699f9c89-2e63-421d-8292-d9c451ef0857")
            .storeId(7878)
            .build();

        addItemResponseResponseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(addItemRequest), AddItemResponse.class);
        assertEquals(HttpStatus.OK, addItemResponseResponseEntity.getStatusCode());

        final var reservationRequestRequest = CreateSoftReservationRequest.builder()
            .rootReference("a1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("600631")
                .storeId(1234)
                .reference("699f9c89-2e63-421d-8292-d9c451ef0857")
                .build()))
            .build();

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(reservationRequestRequest), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.SUCCESS, response.getResult());
        assertEquals("Reservation successful", response.getMessage());
        assertNotNull(response.getReservationStatus());

        var status = response.getReservationStatus();
        assertNotNull(status.getCreatedAt());
        assertNotNull(status.getUpdatedAt());
        assertEquals("a1d33ea5-5971-4452-80c1-0a3b4247cd86", status.getRootReference());

        assertThat(status.getItems()).hasSize(1);
        assertThat(status.getItems()).extracting("itemNumber", "reservationType", "warehouseId", "storeId")
            .contains(tuple("600631", ReservationType.SOFT, null, 1234));
        assertThat(status.getItems().getFirst().getExpireTime()).isNotNull();

        var clickAndCollectStatusEntity = template.exchange("/v1/reservations/a1d33ea5-5971-4452-80c1-0a3b4247cd86/350693551443011", HttpMethod.PUT, null, PrepareReservationResponse.class);
        assertEquals(HttpStatus.OK, clickAndCollectStatusEntity.getStatusCode());

        var clickAndCollectStatusResult = clickAndCollectStatusEntity.getBody();
        assertNotNull(clickAndCollectStatusResult);

        assertThat(clickAndCollectStatusResult.getResult()).isEqualTo(PrepareReservationResult.ITEM_NOT_SELLABLE);
        assertThat(clickAndCollectStatusResult.getMessage()).isEqualTo("Identifier 350693551443011 is not sellable");

        clickAndCollectStatusEntity = template.exchange("/v1/reservations/a1d33ea5-5971-4452-80c1-0a3b4247cd86/869956001444671", HttpMethod.PUT, null, PrepareReservationResponse.class);
        assertEquals(HttpStatus.OK, clickAndCollectStatusEntity.getStatusCode());

        clickAndCollectStatusResult = clickAndCollectStatusEntity.getBody();
        assertNotNull(clickAndCollectStatusResult);

        assertThat(clickAndCollectStatusResult.getResult()).isEqualTo(PrepareReservationResult.ITEM_IN_OTHER_STORE);
        assertThat(clickAndCollectStatusResult.getMessage()).isEqualTo("Identifier 869956001444671 is in a different store");

        clickAndCollectStatusEntity = template.exchange("/v1/reservations/a1d33ea5-5971-4452-80c1-0a3b4247cd86/358845026215232", HttpMethod.PUT, null, PrepareReservationResponse.class);
        assertEquals(HttpStatus.OK, clickAndCollectStatusEntity.getStatusCode());

        clickAndCollectStatusResult = clickAndCollectStatusEntity.getBody();
        assertNotNull(clickAndCollectStatusResult);

        assertThat(clickAndCollectStatusResult.getMessage()).isEqualTo("Item moved to reservation shelf.");

        // find event to make sure we updated the status
        var stockItemEvents = stockItemEventRepository.findAll();
        var stockItemEvent = stockItemEvents.stream().reduce((first, second) -> second).orElse(null);
        assertNotNull(stockItemEvent);
        assertThat(stockItemEvent.getStockItem().getLocation()).isEqualTo(LocationType.RESERVATION_DRAWER);
        assertThat(stockItemEvent.getEvent()).isEqualTo(ItemEventType.ITEM_MOVED_TO_RESERVATION_SHELF);

        // call remove from stock on StockController
        var removeResponseEntity = template.exchange("/v1/stock-item", HttpMethod.DELETE, new HttpEntity<>(RemoveItemsRequest.builder()
            .storeId(1234)
            .rootReference("a1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .shipmentTrackingId("699f9c89-2e63-421d-8292-d9c451ef0857")
            .items(List.of(RemoveItem.builder()
                .itemNumber("600631")
                .reference("699f9c89-2e63-421d-8292-d9c451ef0857")
                .serialDetail(List.of(SerialDetail.builder()
                    .type(ItemDetailType.IMEI)
                    .value("358845026215232")
                    .build()))
                .build()))
            .build()), RemoveItemsResponse.class);

        assertThat(removeResponseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(removeResponseEntity.getBody()).isNotNull();
        assertThat(removeResponseEntity.getBody().getResult()).isEqualTo(Result.SUCCESS);
        assertThat(removeResponseEntity.getBody().getMessage()).isEqualTo("Items removed successfully");

    }

    // 348180
   @Test
    @DisplayName("Click and collect response without serial number")
    void testClickAndCollectHandlerWithoutSerialNumber() throws IOException {
        mockIrisItemGet("348180");
        mockIrisProductCatalogGet("348180");
        mockIrisProductCatalogGetEan("5707241101484");
        mockAnyFrontendNotification();
        mockGetStore(7859);
        mockGetCustomerShipment("d1d33ea5-5971-4452-80c1-0a3b4247cd86");
        var request = AddNonSerialItemRequest.builder()
            .itemCount(5)
            .storeId(1)
            .itemNumber("348180")
            .status(StatusType.SELLABLE)
            .event(ItemEventType.ITEM_RESERVED)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("899f9c89-2e63-421d-8292-d9c451ef0857")
            .build();
        var addItemResponseResponseEntity = template.exchange("/v1/management/stock-item-non-serial", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);
        assertEquals(HttpStatus.OK, addItemResponseResponseEntity.getStatusCode());

        var addItemResponse = addItemResponseResponseEntity.getBody();
        assertThat(addItemResponse).isNotNull();
        assertThat(addItemResponse.getMessage()).isEqualTo("Item added to store");
        assertThat(addItemResponse.getResult()).isEqualTo(Result.SUCCESS);

        final var reservationRequestRequest = CreateSoftReservationRequest.builder()
            .rootReference("d1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("348180")
                .storeId(1)
                .reference("699f9c89-2e63-421d-8292-d9c451ef0857")
                .build()))
            .build();

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(reservationRequestRequest), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.SUCCESS, response.getResult());
        assertEquals("Reservation successful", response.getMessage());
        assertNotNull(response.getReservationStatus());

        var status = response.getReservationStatus();
        assertNotNull(status.getCreatedAt());
        assertNotNull(status.getUpdatedAt());
        assertEquals("d1d33ea5-5971-4452-80c1-0a3b4247cd86", status.getRootReference());

        assertThat(status.getItems()).hasSize(1);
        assertThat(status.getItems()).extracting("itemNumber", "reservationType", "warehouseId", "storeId")
            .contains(tuple("348180", ReservationType.SOFT, null, 1));
        assertThat(status.getItems().getFirst().getExpireTime()).isNotNull();

        var url = "/v1/reservations/d1d33ea5-5971-4452-80c1-0a3b4247cd86/5707241101484";
        var clickAndCollectStatusEntity = template.exchange(url, HttpMethod.PUT, null, PrepareReservationResponse.class);
        assertEquals(HttpStatus.OK, clickAndCollectStatusEntity.getStatusCode());

        var clickAndCollectStatusResult = clickAndCollectStatusEntity.getBody();
        assertNotNull(clickAndCollectStatusResult);

        assertThat(clickAndCollectStatusResult.getMessage()).isEqualTo("Item moved to reservation shelf.");

        // find event to make sure we updated the status
        var stockItemEvents = stockItemEventRepository.findAll();
        var stockItemEvent = stockItemEvents.stream().reduce((first, second) -> second).orElse(null);
        assertNotNull(stockItemEvent);
        assertThat(stockItemEvent.getStockItem().getLocation()).isEqualTo(LocationType.RESERVATION_DRAWER);
        assertThat(stockItemEvent.getEvent()).isEqualTo(ItemEventType.ITEM_MOVED_TO_RESERVATION_SHELF);

        var removeResponseEntity = template.exchange("/v1/stock-item", HttpMethod.DELETE, new HttpEntity<>(RemoveItemsRequest.builder()
            .storeId(1)
            .rootReference("d1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .shipmentTrackingId("699f9c89-2e63-421d-8292-d9c451ef0857")
            .items(List.of(RemoveItem.builder()
                .itemNumber("348180")
                .reference("799f9c89-2e63-421d-8292-d9c451ef0857")
                .build()))
            .build()), RemoveItemsResponse.class);

        assertThat(removeResponseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(removeResponseEntity.getBody()).isNotNull();
        assertThat(removeResponseEntity.getBody().getResult()).isEqualTo(Result.SUCCESS);
        assertThat(removeResponseEntity.getBody().getMessage()).isEqualTo("Items removed successfully");
    }

    @Test
    @DisplayName("Cancel Click and collect reservation")
    void testCancelClickAndCollect() throws IOException {
        mockIrisItemGet("600631");
        mockIrisProductCatalogGet("600631");
        mockAnyFrontendNotification();
        mockGetCustomerShipment("c1d33ea5-5971-4452-80c1-0a3b4247cd86");
        mockGetStore(7878);

        var addItemRequest = AddItemRequest.builder()
            .item(
                Item.builder()
                    .itemNumber("600631")
                    .serialDetail(
                        List.of(SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("359708828232517")
                            .build()))
                    .build())
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("899f9c89-2e63-421d-8292-d9c451ef0857")
            .storeId(7878)
            .build();

        var addItemResponseResponseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(addItemRequest), AddItemResponse.class);
        assertEquals(HttpStatus.OK, addItemResponseResponseEntity.getStatusCode());

        var addItemResponse = addItemResponseResponseEntity.getBody();
        assertThat(addItemResponse).isNotNull();
        assertThat(addItemResponse.getMessage()).isEqualTo("Item added to store");
        assertThat(addItemResponse.getResult()).isEqualTo(Result.SUCCESS);

        final var reservationRequestRequest = CreateSoftReservationRequest.builder()
            .rootReference("c1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("600631")
                .storeId(7878)
                .reference("699f9c89-2e63-421d-8292-d9c451ef0857")
                .build()))
            .build();

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(reservationRequestRequest), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.SUCCESS, response.getResult());
        assertEquals("Reservation successful", response.getMessage());
        assertNotNull(response.getReservationStatus());

        var status = response.getReservationStatus();
        assertNotNull(status.getCreatedAt());
        assertNotNull(status.getUpdatedAt());
        assertEquals("c1d33ea5-5971-4452-80c1-0a3b4247cd86", status.getRootReference());

        assertThat(status.getItems()).hasSize(1);
        assertThat(status.getItems()).extracting("itemNumber", "reservationType", "warehouseId", "storeId")
            .contains(tuple("600631", ReservationType.SOFT, null, 7878));
        assertThat(status.getItems().get(0).getExpireTime()).isNotNull();

        var url = "/v1/reservations/c1d33ea5-5971-4452-80c1-0a3b4247cd86/359708828232517?triggerNotifications=false";
        var clickAndCollectStatusEntity = template.exchange(url, HttpMethod.PUT, null, PrepareReservationResponse.class);
        var clickAndCollectStatusResult = clickAndCollectStatusEntity.getBody();
        assertNotNull(clickAndCollectStatusResult);
        assertThat(clickAndCollectStatusResult.getMessage()).isEqualTo("Item moved to reservation shelf.");

        assertEquals(HttpStatus.OK, clickAndCollectStatusEntity.getStatusCode());

        // find event to make sure we updated the status
        var stockItemEvents = stockItemEventRepository.findAll();
        var stockItemEvent = stockItemEvents.stream().reduce((first, second) -> second).orElseGet(null);
        assertNotNull(stockItemEvent);
        assertThat(stockItemEvent.getStockItem().getLocation()).isEqualTo(LocationType.RESERVATION_DRAWER);
        assertThat(stockItemEvent.getEvent()).isEqualTo(ItemEventType.ITEM_MOVED_TO_RESERVATION_SHELF);

        stubFor(get(urlEqualTo("/mockShipping/v1/shipment/customer/c1d33ea5-5971-4452-80c1-0a3b4247cd86"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/shipping/c1d33ea5-5971-4452-80c1-0a3b4247cd86cancel.json"))));

        // move reservation from drawer to stock
        var moveReservation = template.exchange("/v1/reservations/c1d33ea5-5971-4452-80c1-0a3b4247cd86", HttpMethod.DELETE, null, HandleCancelReservationResponse.class);
        assertEquals(HttpStatus.OK, moveReservation.getStatusCode());
        assertThat(moveReservation.getBody()).isNotNull();
        assertEquals(Result.SUCCESS, moveReservation.getBody().getResult());

        assertThat(moveReservation.getBody().getStorePickupOrder().getItems().get(0).getDestination()).isEqualTo(Destination.STOCK);

        // find event to make sure we updated the status
        stockItemEvents = stockItemEventRepository.findAll();
        stockItemEvent = stockItemEvents.stream().reduce((first, second) -> second).orElse(null);
        assertNotNull(stockItemEvent);
        assertThat(stockItemEvent.getStockItem().getLocation()).isEqualTo(LocationType.IN_STORE);
        assertThat(stockItemEvent.getEvent()).isEqualTo(ItemEventType.ITEM_MOVED_TO_IN_STORE_STOCK);

    }

    private void mockIrisProductCatalogGetEan(final String ean) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/item-catalog/ean/" + ean))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/product-catalog-" + ean + ".json"))));
    }

    protected void mockAnyFrontendNotification() {
        stubFor(post(urlEqualTo("/mockFrontendNotifierService/send-to-store"))
            .withRequestBody(containing("payload"))
            .withRequestBody(containing("storeId"))
            .withRequestBody(containing("type"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("OK")));
    }

    private void mockGetCustomerShipments() throws IOException {
        stubFor(get(urlEqualTo("/mockShipping/v1/shipment/customer?storeId=7859&status=CREATED&page=0&size=10&sortDirection=DESC"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/shipping/store-pickups.json"))));
    }

    private void mockGetCustomerShipment(String rootReference) throws IOException {
        stubFor(get(urlEqualTo("/mockShipping/v1/shipment/customer/" + rootReference))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/shipping/" + rootReference + ".json"))));
    }

    private String getResponse(final String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)));
    }

    private void mockIrisProductCatalogGet(final String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/item-catalog/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/product-catalog-" + itemNumber + ".json"))));
    }

    private void mockIrisItemGet(final String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/stock-item/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/" + itemNumber + ".json"))));
    }

    private void mockGetStore(Integer storeId) throws IOException {
        stubFor(get(urlEqualTo("/mockStore/v1/store/" + storeId))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/store/store-" + storeId + ".json"))));
    }
}
