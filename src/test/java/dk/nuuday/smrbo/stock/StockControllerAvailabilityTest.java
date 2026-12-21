package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.ItemDetails;
import dk.nuuday.smrbo.stock.model.item.ItemDetailsResponse;
import dk.nuuday.smrbo.stock.model.item.ItemReservation;
import dk.nuuday.smrbo.stock.model.reservation.CreateSoftReservationRequest;
import dk.nuuday.smrbo.stock.model.reservation.ReservationType;
import dk.nuuday.smrbo.stock.model.stock.BulkStockAvailabilityRequest;
import dk.nuuday.smrbo.stock.model.stock.BulkStockAvailabilityResponse;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.model.stock.StockAvailabilityResponse;
import dk.nuuday.smrbo.stock.model.stock.StockItems;
import dk.nuuday.smrbo.stock.model.stock.StockReservationResponse;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.ReservationItemRepository;
import dk.nuuday.smrbo.stock.repositories.ReservationRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemDetailRepository;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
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
class StockControllerAvailabilityTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private ReservationItemRepository reservationItemRepository;
    @Autowired
    private StockItemRepository stockItemRepository;
    @Autowired
    private StockItemDetailRepository stockItemDetailRepository;
    @Autowired
    private StockItemEventRepository stockItemEventRepository;
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;

    @BeforeEach
    void beforeTests() {
        stockItemRepository.deleteAll();
        reservationItemRepository.deleteAll();
        reservationRepository.deleteAll();
        stockItemDetailRepository.deleteAll();
        stockItemEventRepository.deleteAll();

        itemDetailsRepository.deleteAll();

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("600631")
            .ean("194252013809")
            .description("iPhone 12 mini 64GB Red")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .build());

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("351299")
            .ean("5707241102177")
            .description("Huawei E-5785 4G MBB router Cat-6 Klargjort")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .backOrderAllow(Boolean.TRUE)
            .backOrderFromDate(LocalDate.of(1900, 1, 1))
            .backOrderToDate(LocalDate.of(2900, 1, 1))
            .backOrderMaxCount(100)
            .build());

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("602174")
            .ean("194253374992")
            .description("iPhone 14 Plus 256GB Lilla")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .backOrderAllow(Boolean.TRUE)
            .backOrderFromDate(LocalDate.of(1900, 1, 1))
            .backOrderToDate(LocalDate.of(2900, 1, 1))
            .backOrderMaxCount(100)
            .build());
    }

    @Test
    @DisplayName("Get item availability for store id and item with empty stock")
    void getStockItemAvailabilityInStoreWithEmptyStock() throws IOException {

        mockIrisProductCatalogGet("602174");

        var responseEntity = template.getForEntity("/v1/availability?storeId=1000&itemNumber=602174", StockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getTrackingId()).isNotEmpty();
        assertThat(response.getMessage()).isEqualTo("Returning stock availability");

        assertThat(response.getItemsAvailabilities()).isNotNull();

        var availability = response.getItemsAvailabilities();

        assertThat(availability.getItemNumber()).isEqualTo("602174");
        assertThat(availability.getEanValue()).isEqualTo("194253374992");
        assertThat(availability.getItemDescription()).isEqualTo("iPhone 14 Plus 256GB Lilla");
        assertThat(availability.getAvailableQty()).isZero();
        assertThat(availability.getReservedQty()).isZero();
        assertThat(availability.getAvailabilityDate()).isNull();
    }

    @Test
    @DisplayName("Get item availability for store id and item with Pre Order quantity")
    void getStockItemAvailabilityInStoreWithPreOrderQty() throws IOException {

        mockIrisProductCatalogGet("602174");
        mockIrisItemGet("602174");
        var itemDetails = new ItemDetails();
        itemDetails.setItemNumber("602174");
        itemDetails.setDescription("iPhone 14 Plus 256GB Lilla");
        itemDetails.setCostPrice(BigDecimal.valueOf(7449));
        itemDetails.setEan("194253374992");
        itemDetails.setAssortmentStatus(AssortmentStatus.ASSORTMENT);
        itemDetails.setItemGroup("RA09");
        itemDetails.setEstimatedDeliveryDate(LocalDateTime.now());

        var responseEntityItemDetail = template.postForEntity("/v1/item/details", itemDetails, ItemDetailsResponse.class);
        assertEquals(HttpStatus.OK, responseEntityItemDetail.getStatusCode());

        var responseEntity = template.getForEntity("/v1/availability?storeId=1000&itemNumber=602174", StockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getTrackingId()).isNotEmpty();
        assertThat(response.getMessage()).isEqualTo("Returning stock availability");

        assertThat(response.getItemsAvailabilities()).isNotNull();

        var availability = response.getItemsAvailabilities();

        assertThat(availability.getItemNumber()).isEqualTo("602174");
        assertThat(availability.getEanValue()).isEqualTo("194253374992");
        assertThat(availability.getItemDescription()).isEqualTo("iPhone 14 Plus 256GB Lilla");
        assertThat(availability.getAvailableQty()).isZero();
        assertThat(availability.getReservedQty()).isZero();
        assertThat(availability.getPreBackOrderQty()).isNull();
        assertThat(availability.getAvailabilityDate()).isNull();
    }


    @Test
    @DisplayName("Get unknown item availability for warehouse")
    void getStockUknownItemAvailabilityForWarehouse() {

        var responseEntity = template.getForEntity("/v1/availability?warehouseId=1&itemNumber=6021741", StockAvailabilityResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertThat(response.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getTrackingId()).isNotEmpty();
        assertThat(response.getMessage()).isEqualTo("itemNumber 6021741 is not available for reservation");
    }

    @Test
    @DisplayName("Get unknown item availability for store")
    void getStockUknownItemAvailabilityForStore() {

        var responseEntity = template.getForEntity("/v1/availability?storeId=1&itemNumber=6021741", StockAvailabilityResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertThat(response.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getTrackingId()).isNotEmpty();
        assertThat(response.getMessage()).isEqualTo("itemNumber 6021741 is not available for reservation");
    }

    @Test
    @DisplayName("Check that we have input validation for availability lookup")
    void getAvailabilityHasInputValidation() {

        var responseEntity = template.getForEntity("/v1/availability", StockAvailabilityResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertThat(response.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getTrackingId()).isNotEmpty();
        assertThat(response.getMessage()).isEqualTo("itemNumber: Required request parameter 'itemNumber' for method parameter type String is not present");
    }

    @Test
    @DisplayName("Get bulk item availability with item that is available in a specific store")
    void getStockItemAvailabilityBulkItemAvailableFromStore() throws IOException {

        mockIrisProductCatalogGet("600631");
        mockIrisItemGet("600631");
        populateLocalStockWith("600631");

        final var reservationRequest = CreateSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("600631")
                .storeId(7858)
                .reference("899f9c89-2e63-421d-8292-d9c451ef0857")
                .build()))
            .build();

        var reservationResponseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(reservationRequest), StockReservationResponse.class);

        var reservationResponse = reservationResponseEntity.getBody();
        assertNotNull(reservationResponse);

        assertEquals("Reservation successful", reservationResponse.getMessage());
        assertEquals(Result.SUCCESS, reservationResponse.getResult());
        assertNotNull(reservationResponse.getReservationStatus());


        var updatedReservationStatusEntity = template.getForEntity("/v1/reservation/b1d33ea5-5971-4452-80c1-0a3b4247cd86", StockReservationResponse.class);
        assertEquals(HttpStatus.OK, updatedReservationStatusEntity.getStatusCode());

        var updatedReservationResponse = updatedReservationStatusEntity.getBody();

        Comparator<LocalDateTime> truncateSeconds = (a, exp) ->
            a.isAfter(exp.truncatedTo(ChronoUnit.SECONDS)) ? 0 : 1;

        assertThat(reservationResponse.getReservationStatus())
            .usingRecursiveComparison()
            .withComparatorForType(truncateSeconds, LocalDateTime.class)
            .isEqualTo(updatedReservationResponse.getReservationStatus());

        final var bulkRequest = new BulkStockAvailabilityRequest(StockItems.builder()
            .itemNumber(List.of("600631", "337645", "338017", "338070G", "339432", "339433", "339434"))
            .storeId(7858)
            .build());

        var responseEntity = template.exchange("/v1/bulk-availability", HttpMethod.POST, new HttpEntity<>(bulkRequest), BulkStockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getTrackingId()).isNotEmpty();
        assertThat(response.getMessage()).isEqualTo("Returning stock availability");

        assertThat(response.getItemsAvailabilities()).hasSize(1);

        final var item = response.getItemsAvailabilities().get(0);

        assertThat(item.getItemNumber()).isEqualTo("600631");
        assertThat(item.getEanValue()).isEqualTo("194252013809");
        assertThat(item.getWarehouses()).isNull();
        assertThat(item.getStores()).hasSize(1);

        final var storeItem = item.getStores().get(0);

        assertThat(storeItem.getAvailableQty()).isEqualTo(9);
        assertThat(storeItem.getStoreId()).isEqualTo(7858);
    }

    @Test
    @DisplayName("Get item availability for store id and item with stock")
    void getStockItemAvailabilityInStoreWithStock() throws IOException {

        mockIrisProductCatalogGet("600631");
        mockIrisItemGet("600631");

        populateLocalStockWith("600631");

        var responseEntity = template.getForEntity("/v1/availability?storeId=7858&itemNumber=600631", StockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getTrackingId()).isNotEmpty();
        assertThat(response.getMessage()).isEqualTo("Returning stock availability");

        assertThat(response.getItemsAvailabilities()).isNotNull();

        var availability = response.getItemsAvailabilities();

        assertThat(availability.getItemNumber()).isEqualTo("600631");
        assertThat(availability.getEanValue()).isEqualTo("194252013809");
        assertThat(availability.getItemDescription()).isEqualTo("iPhone 12 mini 64GB Red");
        assertThat(availability.getAvailableQty()).isEqualTo(10);
        assertThat(availability.getReservedQty()).isZero();
        assertThat(availability.getAvailabilityDate()).isNull();

        final var reservationRequest = CreateSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("600631")
                .storeId(7858)
                .reference("899f9c89-2e63-421d-8292-d9c451ef0857")
                .build()))
            .build();

        var reservationResponseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(reservationRequest), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, reservationResponseEntity.getStatusCode());

        var reservationResponse = reservationResponseEntity.getBody();
        assertNotNull(reservationResponse);

        assertEquals("Reservation successful", reservationResponse.getMessage());
        assertEquals(Result.SUCCESS, reservationResponse.getResult());
        assertNotNull(reservationResponse.getReservationStatus());

        var status = reservationResponse.getReservationStatus();
        assertNotNull(status.getCreatedAt());
        assertNotNull(status.getUpdatedAt());
        assertEquals("b1d33ea5-5971-4452-80c1-0a3b4247cd86", status.getRootReference());

        assertThat(status.getItems()).hasSize(1);
        assertThat(status.getItems()).extracting("itemNumber", "reservationType", "warehouseId", "storeId")
            .contains(tuple("600631", ReservationType.SOFT, null, 7858));
        assertThat(status.getItems().get(0).getExpireTime()).isNotNull();


        var refreshedAvailabilityEntity = template.getForEntity("/v1/availability?storeId=7858&itemNumber=600631", StockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, refreshedAvailabilityEntity.getStatusCode());

        var refreshedResponse = refreshedAvailabilityEntity.getBody();
        assertNotNull(refreshedResponse);

        assertThat(refreshedResponse.getResult()).isEqualTo(Result.SUCCESS);

        assertThat(refreshedResponse.getItemsAvailabilities()).isNotNull();

        var refreshedAvailability = refreshedResponse.getItemsAvailabilities();

        assertThat(refreshedAvailability.getItemNumber()).isEqualTo("600631");
        assertThat(availability.getEanValue()).isEqualTo("194252013809");
        assertThat(refreshedAvailability.getItemDescription()).isEqualTo("iPhone 12 mini 64GB Red");
        assertThat(refreshedAvailability.getAvailableQty()).isEqualTo(9);
        assertThat(refreshedAvailability.getReservedQty()).isEqualTo(1);
        assertThat(refreshedAvailability.getAvailabilityDate()).isNull();
    }

    private void populateLocalStockWith(final String itemNumber) {
        var storeIds = List.of(7858, 7866, 7873, 7875);

        for (var storeId : storeIds) {
            for (int i = 0; i < 10; i++) {
                stockItemRepository.save(StockItem.builder()
                    .itemNumber(itemNumber)
                    .storeId(storeId)
                    .added(LocalDateTime.now())
                    .costPrice(BigDecimal.ONE)
                    .currentValue(BigDecimal.ONE)
                    .location(LocationType.IN_STORE)
                    .status(StatusType.SELLABLE)
                    .build());
            }
        }
    }

    @Test
    @DisplayName("Get item availability for warehouse")
    void getStockItemAvailabilityForWarehouse() throws IOException {

        mockIrisItemGet("602174");

        var responseEntity = template.getForEntity("/v1/availability?warehouseId=1&itemNumber=602174", StockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getTrackingId()).isNotEmpty();
        assertThat(response.getMessage()).isEqualTo("Returning stock availability for warehouse");

        assertThat(response.getItemsAvailabilities()).isNotNull();

        var availability = response.getItemsAvailabilities();

        assertThat(availability.getItemNumber()).isEqualTo("602174");
        assertThat(availability.getEanValue()).isEqualTo("194253374992");
        assertThat(availability.getItemDescription()).isEqualTo("iPhone 14 Plus 256GB Lilla");
        assertThat(availability.getAvailableQty()).isEqualTo(8);
        assertThat(availability.getReservedQty()).isZero();
        assertThat(availability.getAvailabilityDate()).isNull();
        assertThat(availability.getPreBackOrderQty()).isNull();
    }

    @Test
    @DisplayName("Get item availability for warehouse with preorder")
    void getStockItemAvailabilityForWarehouseWithPreorder() throws IOException {

        mockIrisItemGet("351299");

        var responseEntity = template.getForEntity("/v1/availability?warehouseId=1&itemNumber=351299", StockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getTrackingId()).isNotEmpty();
        assertThat(response.getMessage()).isEqualTo("Returning stock availability for warehouse");

        assertThat(response.getItemsAvailabilities()).isNotNull();

        var availability = response.getItemsAvailabilities();

        assertThat(availability.getItemNumber()).isEqualTo("351299");
        assertThat(availability.getEanValue()).isEqualTo("5707241102177");
        assertThat(availability.getItemDescription()).isEqualTo("Huawei E-5785 4G MBB router Cat-6 Klargjort");
        assertThat(availability.getAvailableQty()).isZero();
        assertThat(availability.getReservedQty()).isZero();
        assertThat(availability.getAvailabilityDate()).isEqualTo(LocalDate.of(2900, 1,1));
        assertThat(availability.getPreBackOrderQty()).isEqualTo(100);
    }

    @Test
    @DisplayName("Get bulk item availability with item that is available")
    void getStockItemAvailabilityBulkItemAvailable() throws IOException {

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("338017")
            .ean("194252013809")
            .description("iPhone 12 mini 64GB Red")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .build());

        mockIrisItemGet("338017");

        final var reservationRequest = CreateSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("338017")
                .warehouseId(1)
                .reference("899f9c89-2e63-421d-8292-d9c451ef0857")
                .build()))
            .build();

        var reservationResponseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(reservationRequest), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, reservationResponseEntity.getStatusCode());

        var reservationResponse = reservationResponseEntity.getBody();
        assertNotNull(reservationResponse);

        mockIrisItemBulk("300171", "337645", "338017", "338070G", "339432", "339433", "339434");
        populateLocalStockWith("338017");

        final var bulkRequest = new BulkStockAvailabilityRequest(StockItems.builder()
            .itemNumber(List.of("300171", "337645", "338017", "338070G", "339432", "339433", "339434"))
            .build());

        var responseEntity = template.exchange("/v1/bulk-availability", HttpMethod.POST, new HttpEntity<>(bulkRequest), BulkStockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getTrackingId()).isNotEmpty();
        assertThat(response.getMessage()).isEqualTo("Returning stock availability");

        assertThat(response.getItemsAvailabilities()).hasSize(4);

        final var item = response.getItemsAvailabilities().get(0);

        assertThat(item.getItemNumber()).isEqualTo("338017");
        assertThat(item.getEanValue()).isEqualTo("194252013809");

        final var warehouseItem = item.getWarehouses().get(0);

        assertThat(warehouseItem.getAvailableQty()).isEqualTo(148);

        assertThat(item.getStores()).hasSize(4);
    }

    @Test
    @DisplayName("Get bulk item availability with item that does not exist")
    void getStockItemAvailabilityBulkItemNotExists() throws IOException {

        mockIrisItemBulk("600639");

        final var bulkRequest = new BulkStockAvailabilityRequest(StockItems.builder()
            .itemNumber(List.of("600639"))
            .build());

        var responseEntity = template.exchange("/v1/bulk-availability", HttpMethod.POST, new HttpEntity<>(bulkRequest), BulkStockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getTrackingId()).isNotEmpty();
        assertThat(response.getMessage()).isEqualTo("None of the provided items are available.");

        assertThat(response.getItemsAvailabilities()).isEmpty();
    }

    @Test
    @DisplayName("Get bulk item availability with item that has zero available")
    void getStockItemAvailabilityBulkNoItemsAvailable() throws IOException {

        mockIrisItemBulk("602174");

        final var bulkRequest = new BulkStockAvailabilityRequest(StockItems.builder()
            .itemNumber(List.of("602174"))
            .build());

        var responseEntity = template.exchange("/v1/bulk-availability", HttpMethod.POST, new HttpEntity<>(bulkRequest), BulkStockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getTrackingId()).isNotEmpty();
        assertThat(response.getMessage()).isEqualTo("Returning stock availability");

    }

    private String getResponse(final String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)));
    }

    private void mockIrisItemBulk(final String... itemNumbers) throws IOException {
        // build id string if more than 1
        final String itemNumbersString = String.join(",", itemNumbers);
        stubFor(post(urlEqualTo("/mockIris/v1/stock-item")).withRequestBody(containing(getBulkRequestString(itemNumbers)))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/" + itemNumbersString + "_bulk.json"))));
    }

    private void mockIrisItemGet(final String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/stock-item/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/" + itemNumber + ".json"))));
    }

    private void mockIrisProductCatalogGet(final String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/item-catalog/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/product-catalog-" + itemNumber + ".json"))));
    }


    private String getBulkRequestString(String... itemNumbers) {
        String[] items = new String[itemNumbers.length];
        for (int i = 0; i < itemNumbers.length; i++) {
            items[i] = "{\"itemNumber\":\"" + itemNumbers[i] + "\"}";
        }
        return "[" + String.join(",", items) + "]";
    }

}
