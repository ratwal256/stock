package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AddItemRequest;
import dk.nuuday.smrbo.stock.model.item.AddItemResponse;
import dk.nuuday.smrbo.stock.model.item.AddNonSerialItemRequest;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.Item;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.RemoveItemsResponse;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.item.StoreItemsStatusResponse;
import dk.nuuday.smrbo.stock.model.item.UpdateItemRequest;
import dk.nuuday.smrbo.stock.model.item.UpdateItemResponse;
import dk.nuuday.smrbo.stock.model.item.UpdateSerialItemRequest;
import dk.nuuday.smrbo.stock.model.item.UpdateStatusNonSerialItemRequest;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemDetailRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemEventRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.StockItemService;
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
import java.math.RoundingMode;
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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
@AutoConfigureObservability
class StockManagementControllerTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private StockItemRepository stockItemRepository;
    @Autowired
    private StockItemDetailRepository stockItemDetailRepository;
    @Autowired
    private StockItemEventRepository stockItemEventRepository;
    @Autowired
    private StockItemService stockItemService;
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;

    @BeforeEach
    void cleanup() {
        stockItemRepository.deleteAll();
        stockItemDetailRepository.deleteAll();
        stockItemEventRepository.deleteAll();
        itemDetailsRepository.deleteAll();

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("602152")
            .costPrice(BigDecimal.valueOf(5995))
            .build());
        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("600631")
            .costPrice(BigDecimal.valueOf(3854))
            .build());
        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("600948")
            .costPrice(BigDecimal.valueOf(170.32))
            .build());
    }

    @DisplayName("Test that we can move non serial items to repair center and back")
    @Test
    void testRepairCenterForNonSerialItem() throws IOException {
        mockIrisProductCatalogGet("600948");

        var request = AddNonSerialItemRequest.builder()
            .itemCount(1)
            .storeId(7878)
            .itemNumber("600948")
            .status(StatusType.SELLABLE)
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("10000")
            .build();
        var responseEntity = template.exchange("/v1/management/stock-item-non-serial", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var updateRequest = UpdateStatusNonSerialItemRequest.builder()
            .itemNumber("600948")
            .event(ItemEventType.ITEM_SENT_TO_REPAIR_CENTER)
            .eventKey(ItemEventKeyType.CASE_ID)
            .eventValue("1234")
            .storeId(7878)
            .fromStatus(StatusType.SELLABLE)
            .toStatus(StatusType.SENT_TO_REPAIR_CENTER)
            .itemCount(1)
            .build();
        var updateNonSerialResponse = template.exchange("/v1/management/stock-item/status/non-serial", HttpMethod.PUT, new HttpEntity<>(updateRequest), UpdateItemResponse.class);
        assertThat(updateNonSerialResponse.getBody()).isNotNull();
        assertThat(updateNonSerialResponse.getBody().getMessage()).isEqualTo("Items updated.");
        assertEquals(Result.SUCCESS, updateNonSerialResponse.getBody().getResult());
        assertEquals(HttpStatus.OK, updateNonSerialResponse.getStatusCode());

        var storeItemsStatusResponse = template.exchange("/v1/item/600948/count?storeId=7878", HttpMethod.GET, null, StoreItemsStatusResponse.class);
        assertThat(storeItemsStatusResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(storeItemsStatusResponse.getBody()).isNotNull();
        assertThat(storeItemsStatusResponse.getBody().getItems()).containsEntry(StatusType.SENT_TO_REPAIR_CENTER, 1);
        assertThat(storeItemsStatusResponse.getBody().getItems()).doesNotContainKey(StatusType.SELLABLE);

        var updateToSellableRequest = UpdateStatusNonSerialItemRequest.builder()
            .itemNumber("600948")
            .event(ItemEventType.ITEM_RECEIVED_FROM_REPAIR_CENTER)
            .eventKey(ItemEventKeyType.CASE_ID)
            .eventValue("1234")
            .storeId(7878)
            .fromStatus(StatusType.SENT_TO_REPAIR_CENTER)
            .toStatus(StatusType.SELLABLE)
            .itemCount(1)
            .build();
        updateNonSerialResponse = template.exchange("/v1/management/stock-item/status/non-serial", HttpMethod.PUT, new HttpEntity<>(updateToSellableRequest), UpdateItemResponse.class);
        assertThat(updateNonSerialResponse.getBody()).isNotNull();
        assertThat(updateNonSerialResponse.getBody().getMessage()).isEqualTo("Items updated.");
        assertEquals(Result.SUCCESS, updateNonSerialResponse.getBody().getResult());
        assertEquals(HttpStatus.OK, updateNonSerialResponse.getStatusCode());

        storeItemsStatusResponse = template.exchange("/v1/item/600948/count?storeId=7878", HttpMethod.GET, null, StoreItemsStatusResponse.class);
        assertThat(storeItemsStatusResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(storeItemsStatusResponse.getBody()).isNotNull();
        assertThat(storeItemsStatusResponse.getBody().getItems()).containsEntry(StatusType.SELLABLE, 1);
        assertThat(storeItemsStatusResponse.getBody().getItems()).doesNotContainKey(StatusType.SENT_TO_REPAIR_CENTER);
    }

    @DisplayName("Test add item without serial to stock with success")
    @Test
    void testAddToStockSunshineNoSerial() throws IOException {

        mockIrisProductCatalogGet("600948");
        var request = AddNonSerialItemRequest.builder()
            .itemCount(1)
            .storeId(7878)
            .itemNumber("600948")
            .status(StatusType.SELLABLE)
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .secondaryKey(ItemEventKeyType.REQUISITION_NO)
            .secondaryValue("3205675")
            .eventValue("10000")
            .build();
        var responseEntity = template.exchange("/v1/management/stock-item-non-serial", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertThat(response).isNotNull();
        assertThat(response.getMessage()).isEqualTo("Item added to store");
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);

        List<StockItem> items = stockItemRepository.findAllByStoreIdAndItemNumberIn(7878, List.of("600948"));
        assertThat(items).hasSize(1);

        var item = items.get(0);

        assertThat(item.getCurrentValue()).isEqualTo(BigDecimal.valueOf(170.32));

        assertThat(item.getItemEvents()).hasSize(1);
        assertThat(item.getItemEvents().get(0).getEvent()).isEqualTo(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER);
        assertThat(item.getItemEvents().get(0).getValue()).isEqualTo("10000");
        assertThat(item.getItemEvents().get(0).getStoreId()).isEqualTo(7878);
        assertThat(item.getItemEvents().get(0).getCreatedBy()).isEqualTo("system");
        assertThat(item.getItemDetails()).isEmpty();
        assertThat(item.getItemEvents().get(0).getSecondaryKey()).isEqualTo(ItemEventKeyType.REQUISITION_NO);
        assertThat(item.getItemEvents().get(0).getSecondaryValue()).isEqualTo("3205675");

    }

    @DisplayName("Test add item with serial to stock with success")
    @Test
    void testAddToStockSunshineWithSerial() throws IOException {

        mockIrisItemGet("602152");
        mockIrisProductCatalogGet("602152");

        var request = AddItemRequest.builder()
            .item(Item.builder()
                .itemNumber("602152")
                .serialDetail(List.of(SerialDetail.builder()
                    .type(ItemDetailType.IMEI)
                    .value("357590498856672")
                    .build()))
                .build())
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("10000")
            .secondaryKey(ItemEventKeyType.REQUISITION_NO)
            .secondaryValue("3205675")
            .storeId(7878)
            .build();

        mockIrisItemGet("602152");

        var responseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);

        var response = responseEntity.getBody();
        assertThat(response).isNotNull();
        assertThat(response.getMessage()).isEqualTo("Item added to store");
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);

        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        List<StockItem> items = stockItemRepository.findAllByStoreIdAndItemNumberIn(7878, List.of("602152"));
        assertThat(items).hasSize(1);

        var item = items.get(0);

        assertThat(item.getCurrentValue()).isEqualTo(BigDecimal.valueOf(5995.0).setScale(2, RoundingMode.HALF_UP));

        assertThat(item.getItemEvents()).hasSize(1);
        assertThat(item.getItemEvents().get(0).getEvent()).isEqualTo(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER);
        assertThat(item.getItemEvents().get(0).getValue()).isEqualTo("10000");
        assertThat(item.getItemDetails()).hasSize(1);
        assertThat(item.getItemDetails().get(0).getDetail()).isEqualTo(ItemDetailType.IMEI);
        assertThat(item.getItemDetails().get(0).getValue()).isEqualTo("357590498856672");
        assertThat(item.getItemEvents().get(0).getSecondaryKey()).isEqualTo(ItemEventKeyType.REQUISITION_NO);
        assertThat(item.getItemEvents().get(0).getSecondaryValue()).isEqualTo("3205675");

    }

    @DisplayName("Test to add returned item again to stock with serial successfully as a part of fix for INC0024709")
    @Test
    void testAddReturnedItemToStockWithSerial() throws IOException {

        mockIrisItemGet("602152");
        mockIrisProductCatalogGet("602152");

        var stockItem = StockItem.builder()
            .itemNumber("602152")
            .added(LocalDateTime.now())
            .currentValue(BigDecimal.valueOf(1000))
            .storeId(7849)
            .status(StatusType.HANDED_TO_CUSTOMER)
            .location(LocationType.REMOVED_FROM_STOCK)
            .costPrice(BigDecimal.valueOf(1000))
            .build();

        var stockItemDetail = StockItemDetail.builder()
            .stockItem(stockItem)
            .detail(ItemDetailType.IMEI)
            .value("357590498856672")
            .build();

        stockItemDetailRepository.save(stockItemDetail);


        var request = AddItemRequest.builder()
            .item(Item.builder()
                .itemNumber("602152")
                .serialDetail(List.of(SerialDetail.builder()
                    .type(ItemDetailType.IMEI)
                    .value("357590498856672")
                    .build()))
                .build())
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("10000")
            .storeId(7878)
            .build();

        mockIrisItemGet("602152");

        var responseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);

        var response = responseEntity.getBody();
        assertThat(response).isNotNull();
        assertThat(response.getMessage()).isEqualTo("Item added to store");
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);

        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        List<StockItem> items = stockItemRepository.findAllByStoreIdAndItemNumberIn(7878, List.of("602152"));
        assertThat(items).hasSize(1);

        var item = items.get(0);

        assertThat(item.getCurrentValue()).isEqualTo(BigDecimal.valueOf(5995.0).setScale(2, RoundingMode.HALF_UP));

        assertThat(item.getItemEvents()).hasSize(1);
        assertThat(item.getItemEvents().get(0).getEvent()).isEqualTo(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER);
        assertThat(item.getItemEvents().get(0).getValue()).isEqualTo("10000");
        assertThat(item.getItemEvents().get(0).getFromStatus()).isEqualTo(StatusType.HANDED_TO_CUSTOMER);
        assertThat(item.getItemEvents().get(0).getToStatus()).isEqualTo(StatusType.SELLABLE);
        assertThat(item.getItemDetails()).hasSize(1);
        assertThat(item.getItemDetails().get(0).getDetail()).isEqualTo(ItemDetailType.IMEI);
        assertThat(item.getItemDetails().get(0).getValue()).isEqualTo("357590498856672");

    }

    @DisplayName("Test add item with serial to stock with item received from repair center event")
    @Test
    void testAddToStockItemReceivedFromRepairCenter() throws IOException {

        mockIrisItemGet("602152");
        mockIrisProductCatalogGet("602152");
        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("602152")
            .itemSerialType(ItemDetailType.IMEI)
            .costPrice(BigDecimal.valueOf(5995))
            .build());

        var request = AddItemRequest.builder()
            .item(Item.builder()
                .itemNumber("602152")
                .serialDetail(List.of(SerialDetail.builder()
                    .type(ItemDetailType.IMEI)
                    .value("357590498856672")
                    .build()))
                .build())
            .event(ItemEventType.ITEM_RECEIVED_FROM_REPAIR_CENTER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("10000")
            .storeId(7878)
            .build();

        mockIrisItemGet("602152");

        var responseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);

        var response = responseEntity.getBody();
        assertThat(response).isNotNull();
        assertThat(response.getMessage()).isEqualTo("Item added to store");
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);

        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        List<StockItem> items = stockItemRepository.findAllByStoreIdAndItemNumberIn(7878, List.of("602152"));
        assertThat(items).hasSize(1);

        var item = items.get(0);

        assertThat(item.getCurrentValue()).isEqualTo(BigDecimal.valueOf(5995.0).setScale(2, RoundingMode.HALF_UP));

        assertThat(item.getItemEvents()).hasSize(1);
        StockItemEvent itemEvent = item.getItemEvents().get(0);
        assertThat(itemEvent.getEvent()).isEqualTo(ItemEventType.ITEM_RECEIVED_FROM_REPAIR_CENTER);
        assertThat(itemEvent.getValue()).isEqualTo("10000");
        assertThat(itemEvent.getStoreId()).isEqualTo(7878);
        assertThat(itemEvent.getCreatedBy()).isEqualTo("system");
        assertThat(itemEvent.getToStatus()).isEqualTo(StatusType.SELLABLE);
        assertThat(item.getItemDetails()).hasSize(1);
        assertThat(item.getItemDetails().get(0).getDetail()).isEqualTo(ItemDetailType.IMEI);
        assertThat(item.getItemDetails().get(0).getValue()).isEqualTo("357590498856672");
    }

    @DisplayName("Test that we can add an item even if it exists in another store.")
    @Test
    void testAddItemExistingInOtherStore() throws IOException {

        var newStockItem = stockItemService.createStockItem("602152", 1234, BigDecimal.valueOf(5995));
        stockItemService.createStockItemDetail(newStockItem, SerialDetail.builder().type(ItemDetailType.IMEI).value("357590498856672").build());
        stockItemService.createStockItemEvents(newStockItem, ItemEventKeyType.EMPLOYEE_ID, "test", ItemEventType.INVENTORY_COUNT_ITEM_ADDED);
        stockItemService.saveStockItemEntity(newStockItem);

        var request = AddItemRequest.builder()
            .item(Item.builder()
                .itemNumber("602152")
                .serialDetail(List.of(SerialDetail.builder()
                    .type(ItemDetailType.IMEI)
                    .value("357590498856672")
                    .build()))
                .build())
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("10000")
            .storeId(7878)
            .build();

        mockIrisItemGet("602152");
        mockIrisProductCatalogGet("602152");

        var responseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var updatedItem = stockItemRepository.findById(newStockItem.getId());
        assertThat(updatedItem).isPresent();
        assertThat(updatedItem.get().getStoreId()).isEqualTo(7878);
    }

    @DisplayName("Test that we reject adding an item that already exists maybe in a same store")
    @Test
    void testRejectExistingItem() throws IOException {

        var newStockItem = stockItemService.createStockItem("602152", 1234, BigDecimal.valueOf(5995));
        stockItemService.createStockItemDetail(newStockItem, SerialDetail.builder().type(ItemDetailType.IMEI).value("357590498856672").build());
        stockItemService.createStockItemEvents(newStockItem, ItemEventKeyType.EMPLOYEE_ID, "test", ItemEventType.INVENTORY_COUNT_ITEM_ADDED);
        stockItemService.saveStockItemEntity(newStockItem);

        var request = AddItemRequest.builder()
            .item(Item.builder()
                .itemNumber("602152")
                .serialDetail(List.of(SerialDetail.builder()
                    .type(ItemDetailType.IMEI)
                    .value("357590498856672")
                    .build()))
                .build())
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("10000")
            .storeId(1234)
            .build();

        mockIrisItemGet("602152");
        mockIrisProductCatalogGet("602152");

        var responseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());
    }

    @DisplayName("Test that we reject adding an item that if serial details are missing.")
    @Test
    void testRejectMissingSerialDetails() throws IOException {
        var request = AddItemRequest.builder()
            .item(Item.builder()
                .itemNumber("602152")
                .build())
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("10000")
            .storeId(1234)
            .build();

        mockIrisItemGet("602152");
        mockIrisProductCatalogGet("602152");

        var responseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());
    }

    @Test
    @DisplayName("remove from local stock by item number")
    void testRemoveFromLocalStockByItemNumber() throws IOException {
        mockIrisItemBulk("600631");
        mockIrisItemGet("600631");
        mockIrisProductCatalogGet("600631");

        var addItemRequest = AddItemRequest.builder()
            .item(Item.builder().itemNumber("600631")
                .serialDetail(
                    List.of(
                        SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("1234").build()
                    )
                ).build())
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("899f9c89-2e63-421d-8292-d9c451ef0857")
            .storeId(1)
            .build();

        var addItemResponseResponseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(addItemRequest), AddItemResponse.class);
        assertEquals(HttpStatus.OK, addItemResponseResponseEntity.getStatusCode());

        var addItemResponse = addItemResponseResponseEntity.getBody();
        assertThat(addItemResponse).isNotNull();
        assertThat(addItemResponse.getMessage()).isEqualTo("Item added to store");
        assertThat(addItemResponse.getResult()).isEqualTo(Result.SUCCESS);

        var removeItemResponse = template.exchange("/v1/management/stock-item/itemNumber?itemNumber=600631&storeId=1&status=SELLABLE&reason=broken&eventType=ITEM_DISCARDED", HttpMethod.DELETE, new HttpEntity<>(addItemRequest), RemoveItemsResponse.class);
        assertEquals(HttpStatus.OK, removeItemResponse.getStatusCode());
        assertThat(removeItemResponse.getBody()).isNotNull();
        assertEquals(Result.SUCCESS, removeItemResponse.getBody().getResult());

        var stockItemEvents = stockItemEventRepository.findAll();
        var stockItemEvent = stockItemEvents.stream().reduce((first, second) -> second).orElseThrow();
        assertNotNull(stockItemEvent);
        assertThat(stockItemEvent.getEvent()).isEqualTo(ItemEventType.ITEM_DISCARDED);
    }

    @Test
    void testVisitation() throws IOException {
        mockIrisItemBulk("600631");
        mockIrisItemGet("600631");

        var addItemRequest = AddItemRequest.builder()
            .item(Item.builder().itemNumber("600631").serialDetail(
                List.of(
                    SerialDetail.builder()
                        .type(ItemDetailType.IMEI)
                        .value("1234").build()
                )
            ).build())
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("899f9c89-2e63-421d-8292-d9c451ef0857")
            .storeId(1)
            .build();

        var addItemResponseResponseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(addItemRequest), AddItemResponse.class);
        assertEquals(HttpStatus.OK, addItemResponseResponseEntity.getStatusCode());

        var addItemResponse = addItemResponseResponseEntity.getBody();
        assertThat(addItemResponse).isNotNull();
        assertThat(addItemResponse.getMessage()).isEqualTo("Item added to store");
        assertThat(addItemResponse.getResult()).isEqualTo(Result.SUCCESS);

        var visitationRequest = UpdateItemRequest.builder()
            .storeId(1)
            .item(Item.builder().itemNumber("600631").build())
            .reason("visitation")
            .event(ItemEventType.OWNED_ITEM_RETURNED_BY_CUSTOMER)
            .locationType(LocationType.IN_STORE)
            .build();

        var visitationResponse = template.exchange("/v1/management/stock-item/visitation", HttpMethod.PUT, new HttpEntity<>(visitationRequest), UpdateItemResponse.class);
        assertEquals(HttpStatus.OK, visitationResponse.getStatusCode());
        assertThat(visitationResponse.getBody()).isNotNull();
        assertEquals(Result.SUCCESS, visitationResponse.getBody().getResult());

        var stockItemEvents = stockItemEventRepository.findAll();
        var stockItemEvent = stockItemEvents.stream().reduce((first, second) -> second).orElseThrow();
        assertNotNull(stockItemEvent);
        assertThat(stockItemEvent.getEvent()).isEqualTo(ItemEventType.OWNED_ITEM_RETURNED_BY_CUSTOMER);

        var stockItem = stockItemRepository.findAllByStoreIdAndItemNumberIn(1, List.of("600631")).stream().findFirst().orElseThrow();
        assertThat(stockItem.getStatus()).isEqualTo(StatusType.VISITATION);
        assertThat(stockItem.getLocation()).isEqualTo(LocationType.BACK_ROOM);
        assertThat(stockItem.getCurrentValue()).isZero();

        var request = UpdateSerialItemRequest.builder()
            .status(StatusType.SELLABLE)
            .item(Item.builder()
                .itemNumber("600631")
                .serialDetail(
                    List.of(
                        SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("1234").build()
                    )
                ).build())
            .eventKey(ItemEventKeyType.COMMENT)
            .eventValue("Ready to rock.")
            .build();

        var updateItemResponse = template.exchange("/v1/management/stock-item/status/serial", HttpMethod.PUT, new HttpEntity<>(request), UpdateItemResponse.class);
        assertEquals(HttpStatus.OK, updateItemResponse.getStatusCode());
        var items = stockItemRepository.findAllByStoreIdAndItemNumber(1, "600631");
        assertThat(items).hasSize(1);
        stockItem = items.get(0);
        assertThat(stockItem.getLocation()).isEqualTo(LocationType.IN_STORE);
        assertThat(stockItem.getStatus()).isEqualTo(StatusType.SELLABLE);
    }

    @Test
    @DisplayName("Add non serialize item to stock")
    void testAddNonSerialItemToStock() throws IOException {
        mockIrisProductCatalogGet("344743");
        var itemDetail = ItemDetail.builder()
            .itemNumber("344743")
            .costPrice(BigDecimal.valueOf(100))
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("RA09")
            .estimatedDeliveryDate(LocalDateTime.now())
            .itemSerialType(ItemDetailType.NONE)
            .build();
        itemDetailsRepository.save(itemDetail);

        var request = AddNonSerialItemRequest.builder()
            .itemCount(5)
            .storeId(1)
            .itemNumber("344743")
            .status(StatusType.SELLABLE)
            .event(ItemEventType.ITEM_RESERVED)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("1122")
            .build();
        var addItemResponseResponseEntity = template.exchange("/v1/management/stock-item-non-serial", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);
        assertEquals(HttpStatus.OK, addItemResponseResponseEntity.getStatusCode());
        var addItemResponse = addItemResponseResponseEntity.getBody();
        assertThat(addItemResponse).isNotNull();
        assertThat(addItemResponse.getMessage()).isEqualTo("Item added to store");
        assertThat(addItemResponse.getResult()).isEqualTo(Result.SUCCESS);
        var stockItems = stockItemRepository.findAllByStoreIdAndItemNumberIn(1, List.of("344743"));
        var stockItemDetail = stockItemDetailRepository.findAll();
        var stockEvent = stockItemEventRepository.findAll();
        assertThat(stockItems).hasSize(5);
        assertThat(stockItemDetail).isEmpty();
        assertThat(stockEvent).hasSize(5);
    }

    @Test
    @DisplayName("Add serialize item to as nom serialize item to stock")
    void testAddWrongNonSerialItemToStock() throws IOException {
        mockIrisProductCatalogGet("600631");
        var itemDetail = ItemDetail.builder()
            .itemNumber("600631")
            .costPrice(BigDecimal.valueOf(100))
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("RA09")
            .estimatedDeliveryDate(LocalDateTime.now())
            .itemSerialType(ItemDetailType.SERIALNO)
            .build();
        itemDetailsRepository.save(itemDetail);
        var request = AddNonSerialItemRequest.builder()
            .itemCount(5)
            .storeId(1)
            .itemNumber("600631")
            .status(StatusType.SELLABLE)
            .event(ItemEventType.ITEM_RESERVED)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("1122")
            .build();
        var addItemResponseResponseEntity = template.exchange("/v1/management/stock-item-non-serial", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, addItemResponseResponseEntity.getStatusCode());
    }

    @Test
    @DisplayName("Update non serialize item from SELLABLE to STOLEN")
    void testUpdateNonSerialItem() throws IOException {
        mockIrisProductCatalogGet("344743");
        var itemDetail = ItemDetail.builder()
            .itemNumber("344743")
            .costPrice(BigDecimal.valueOf(100))
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("RA09")
            .estimatedDeliveryDate(LocalDateTime.now())
            .itemSerialType(ItemDetailType.NONE)
            .build();
        itemDetailsRepository.save(itemDetail);

        var request = AddNonSerialItemRequest.builder()
            .itemCount(5)
            .storeId(1)
            .itemNumber("344743")
            .status(StatusType.SELLABLE)
            .event(ItemEventType.ITEM_RESERVED)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("1122")
            .build();
        var addItemResponseResponseEntity = template.exchange("/v1/management/stock-item-non-serial", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);
        assertEquals(HttpStatus.OK, addItemResponseResponseEntity.getStatusCode());

        var updateRequest = UpdateStatusNonSerialItemRequest.builder()
            .itemNumber("344743")
            .eventKey(ItemEventKeyType.COMMENT)
            .eventValue("Item Stolen.")
            .storeId(1)
            .fromStatus(StatusType.SELLABLE)
            .toStatus(StatusType.STOLEN)
            .itemCount(5)
            .build();
        var updateNonSerialResponse = template.exchange("/v1/management/stock-item/status/non-serial", HttpMethod.PUT, new HttpEntity<>(updateRequest), UpdateItemResponse.class);
        assertEquals(HttpStatus.OK, updateNonSerialResponse.getStatusCode());
        var addItemResponse = updateNonSerialResponse.getBody();
        assertThat(addItemResponse).isNotNull();
        assertThat(addItemResponse.getMessage()).isEqualTo("Items updated.");
        assertThat(addItemResponse.getResult()).isEqualTo(Result.SUCCESS);
        var stockItems = stockItemRepository.findAllByStoreIdAndItemNumberAndStatus(1, "344743", StatusType.STOLEN);
        var stockEvent = stockItemEventRepository.findAll();
        assertThat(stockItems).hasSize(5);
        assertThat(stockEvent).hasSize(10);

        var stockItem = stockItems.get(0);
        assertThat(stockItem.getStatus()).isEqualTo(StatusType.STOLEN);
        assertThat(stockItem.getRemoved()).isNotNull();
        assertThat(stockItem.getItemEvents()).hasSize(2);
    }

    @Test
    @DisplayName("Update status of serialized item with DISCARDED status.")
    void testUpdateSerialStatus() {
        var newStockItem = stockItemService.createStockItem("600631", 1234, BigDecimal.valueOf(5995));

        stockItemService.createStockItemDetail(newStockItem, SerialDetail.builder().type(ItemDetailType.IMEI).value("357590498856672").build());
        stockItemService.createStockItemEvents(newStockItem, ItemEventKeyType.EMPLOYEE_ID, "test", ItemEventType.INVENTORY_COUNT_ITEM_ADDED);
        stockItemService.saveStockItemEntity(newStockItem);

        var request = UpdateSerialItemRequest.builder()
            .status(StatusType.DISCARDED)
            .item(Item.builder()
                .itemNumber("600631")
                .serialDetail(
                    List.of(
                        SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("357590498856672").build()
                    )
                ).build())
            .eventKey(ItemEventKeyType.COMMENT)
            .eventValue("Item discarded.")
            .build();

        var updateItemResponse = template.exchange("/v1/management/stock-item/status/serial", HttpMethod.PUT, new HttpEntity<>(request), UpdateItemResponse.class);
        assertEquals(HttpStatus.OK, updateItemResponse.getStatusCode());
        var items = stockItemRepository.findAllByStoreIdAndItemNumber(1234, "600631");
        assertThat(items).hasSize(1);
        var stockItem = items.get(0);
        var itemEvents = stockItem.getItemEvents();
        assertThat(itemEvents).hasSize(2);
        var stockItemEvent = itemEvents.get(1);
        assertThat(stockItem.getStatus()).isEqualTo(StatusType.DISCARDED);
        assertThat(stockItem.getRemoved()).isNotNull();
        assertThat(stockItemEvent.getKey()).isEqualTo(ItemEventKeyType.COMMENT);
    }

    @Test
    @DisplayName("Update status of serialized item from DISAPPEARED to SELLABLE status.")
    void testUpdateSerialStatusAsSellable() {
        var newStockItem = stockItemService.createStockItem("600631", 1234, BigDecimal.valueOf(5995));
        newStockItem.setCurrentValue(BigDecimal.ZERO);
        stockItemService.createStockItemDetail(newStockItem, SerialDetail.builder().type(ItemDetailType.IMEI).value("357590498856672").build());
        stockItemService.createStockItemEvents(newStockItem, ItemEventKeyType.EMPLOYEE_ID, "test", ItemEventType.INVENTORY_COUNT_ITEM_ADDED);
        stockItemService.updateStatus(newStockItem, StatusType.DISAPPEARED);
        stockItemService.saveStockItemEntity(newStockItem);

        var request = UpdateSerialItemRequest.builder()
            .status(StatusType.SELLABLE)
            .item(Item.builder()
                .itemNumber("600631")
                .serialDetail(
                    List.of(
                        SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("357590498856672").build()
                    )
                ).build())
            .eventKey(ItemEventKeyType.COMMENT)
            .eventValue("Item Sellable.")
            .build();

        var updateItemResponse = template.exchange("/v1/management/stock-item/status/serial", HttpMethod.PUT, new HttpEntity<>(request), UpdateItemResponse.class);
        assertEquals(HttpStatus.OK, updateItemResponse.getStatusCode());
        var items = stockItemRepository.findAllByStoreIdAndItemNumber(1234, "600631");
        assertThat(items).hasSize(1);
        var stockItem = items.get(0);
        var itemEvents = stockItem.getItemEvents();
        assertThat(itemEvents).hasSize(2);

        var event = itemEvents.stream().filter(itemEvent -> itemEvent.getEvent().equals(ItemEventType.OTHER_EVENTS)).findFirst().orElseThrow();

        assertThat(stockItem.getStatus()).isEqualTo(StatusType.SELLABLE);
        assertThat(stockItem.getRemoved()).isNull();
        assertThat(event.getEvent()).isEqualTo(ItemEventType.OTHER_EVENTS);
        assertThat(event.getKey()).isEqualTo(ItemEventKeyType.COMMENT);
        assertThat(event.getValue()).isEqualTo("Item Sellable.");
        assertThat(event.getFromStatus()).isEqualTo(StatusType.DISAPPEARED);
        assertThat(stockItem.getCurrentValue()).isEqualByComparingTo(BigDecimal.valueOf(3854));
        assertThat(event.getToStatus()).isEqualTo(StatusType.SELLABLE);
    }

    @Test
    @DisplayName("Update status of serialized item from SELLABLE to SENT_TO_REPAIR_CENTER status.")
    void testUpdateSerialStatusAsSensToRepair() {
        var newStockItem = stockItemService.createStockItem("600631", 1234, BigDecimal.valueOf(5995));

        stockItemService.createStockItemDetail(newStockItem, SerialDetail.builder().type(ItemDetailType.IMEI).value("357590498856672").build());
        stockItemService.createStockItemEvents(newStockItem, ItemEventKeyType.EMPLOYEE_ID, "test", ItemEventType.INVENTORY_COUNT_ITEM_ADDED);

        stockItemService.saveStockItemEntity(newStockItem);

        var request = UpdateSerialItemRequest.builder()
            .status(StatusType.SENT_TO_REPAIR_CENTER)
            .item(Item.builder()
                .itemNumber("600631")
                .serialDetail(
                    List.of(
                        SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("357590498856672").build()
                    )
                ).build())
            .eventKey(ItemEventKeyType.CASE_ID)
            .eventValue("11223344")
            .build();

        var updateItemResponse = template.exchange("/v1/management/stock-item/status/serial", HttpMethod.PUT, new HttpEntity<>(request), UpdateItemResponse.class);
        assertEquals(HttpStatus.OK, updateItemResponse.getStatusCode());
        var items = stockItemRepository.findAllByStoreIdAndItemNumber(1234, "600631");
        assertThat(items).hasSize(1);
        var stockItem = items.get(0);
        var itemEvents = stockItem.getItemEvents();
        assertThat(itemEvents).hasSize(2);

        assertThat(stockItem.getStatus()).isEqualTo(StatusType.SENT_TO_REPAIR_CENTER);
        assertThat(stockItem.getRemoved()).isNotNull();

        var event = itemEvents.stream().filter(itemEvent -> itemEvent.getEvent().equals(ItemEventType.ITEM_SENT_TO_REPAIR_CENTER)).findFirst().orElseThrow();

        assertThat(event.getEvent()).isEqualTo(ItemEventType.ITEM_SENT_TO_REPAIR_CENTER);
        assertThat(event.getKey()).isEqualTo(ItemEventKeyType.CASE_ID);
        assertThat(event.getValue()).isEqualTo("11223344");
        assertThat(event.getFromStatus()).isEqualTo(StatusType.SELLABLE);
        assertThat(event.getToStatus()).isEqualTo(StatusType.SENT_TO_REPAIR_CENTER);
    }

    private void mockIrisItemGet(final String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/stock-item/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/" + itemNumber + ".json"))));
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

    private String getBulkRequestString(String... itemNumbers) {
        String[] items = new String[itemNumbers.length];
        for (int i = 0; i < itemNumbers.length; i++) {
            items[i] = "{\"itemNumber\":\"" + itemNumbers[i] + "\"}";
        }
        return "[" + String.join(",", items) + "]";
    }

    private void mockIrisProductCatalogGet(final String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/item-catalog/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/product-catalog-" + itemNumber + ".json"))));
    }

    private String getResponse(final String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)));
    }
}
