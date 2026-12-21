package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.model.StatusType;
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
import dk.nuuday.smrbo.stock.model.returns.Item;
import dk.nuuday.smrbo.stock.model.returns.ItemReturnEnums;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsRequest;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsResponse;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemDetailRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemEventRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.ReservationService;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
@AutoConfigureObservability
class StockControllerRemoveFromStockTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private StockItemRepository stockItemRepository;
    @Autowired
    private StockItemDetailRepository stockItemDetailRepository;
    @Autowired
    private StockItemEventRepository stockItemEventRepository;
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;
    @Autowired
    private ReservationService reservationService;

    @BeforeEach
    void cleanup() {
        stockItemRepository.deleteAll();
        stockItemDetailRepository.deleteAll();
        stockItemEventRepository.deleteAll();
        itemDetailsRepository.deleteAll();
    }

    @DisplayName("Test Remove stockItem with success case.")
    @Test
    void testRemoveItemsFromStock() throws InputErrorException {
        // test data to insert to DB.

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("348180")
            .itemSerialType(ItemDetailType.IMEI)
            .build());

        final var stockItem = StockItem.builder()
            .itemNumber("348180")
            .added(LocalDateTime.now())
            .currentValue(BigDecimal.valueOf(1500))
            .storeId(7878)
            .costPrice(BigDecimal.valueOf(1350))
            .location(LocationType.IN_STORE)
            .status(StatusType.SELLABLE)
            .build();

        final var stockItemDetail = StockItemDetail.builder()
            .stockItem(stockItem)
            .detail(ItemDetailType.IMEI)
            .value("352986116114619")
            .updatedAt(LocalDateTime.now())
            .build();
        stockItem.getItemDetails().add(stockItemDetail);

        var stockItemEvent = StockItemEvent.builder()
            .stockItem(stockItem)
            .event(ItemEventType.ITEM_MOVED_TO_IN_STORE_STOCK)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .build();
        stockItem.getItemEvents().add(stockItemEvent);

        StockItem dbStockItem = createStockItem(stockItem);

        reservationService.createSoftReservation(CreateSoftReservationRequest.builder()
            .rootReference("bfa63a1d-e492-4d0b-990a-0aa18eb547c3")
            .expireTimeInSeconds(3600)
            .quoteNumber("12345678")
            .items(List.of(ItemReservation.builder()
                .itemNumber("348180")
                .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
                .build()))
            .build());

        final var request = RemoveItemsRequest.builder()
            .storeId(7878)
            .rootReference("bfa63a1d-e492-4d0b-990a-0aa18eb547c2")
            .quoteNumber("12345678")
            .shipmentTrackingId("c1d33444-5971-4452-80c1-0a3b4247cd86")
            .items(List.of(RemoveItem.builder()
                .itemNumber("348180")
                .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
                .shipmentStatus(ShipmentItemStatus.COLLECTED_IN_STORE)
                .serialDetail(List.of(SerialDetail.builder()
                    .type(ItemDetailType.IMEI)
                    .value("352986116114619")
                    .build()
                ))
                .build()
            )).build();


        var responseEntity = template.exchange("/v1/stock-item", HttpMethod.DELETE, new HttpEntity<>(request), RemoveItemsResponse.class);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        var response = responseEntity.getBody();
        assertThat(response).isNotNull();
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);

        StockItem updatedStockItem = stockItemRepository.findById(dbStockItem.getId()).orElseThrow();
        assertNotNull(updatedStockItem.getRemoved());
        // Test ItemEventTable new row with EventType, EventKey and Event value ie, root reference.
        List<StockItemEvent> itemEvents = updatedStockItem.getItemEvents();

        final var collectedEvent = itemEvents.stream().filter(itemEvent -> itemEvent.getEvent().equals(ItemEventType.ITEM_COLLECTED_IN_STORE)).findFirst().orElseThrow();
        assertThat(collectedEvent.getKey()).isEqualTo(ItemEventKeyType.QUOTE_NUMBER);
        assertThat(collectedEvent.getValue()).isEqualTo("12345678");
        assertThat(collectedEvent.getSecondaryKey()).isEqualTo(ItemEventKeyType.ORDER_ID);
        assertThat(collectedEvent.getSecondaryValue()).isEqualTo("bfa63a1d-e492-4d0b-990a-0aa18eb547c2");
        assertThat(collectedEvent.getFromStatus()).isEqualTo(StatusType.SELLABLE);
        assertThat(collectedEvent.getToStatus()).isEqualTo(StatusType.HANDED_TO_CUSTOMER);
    }

    @DisplayName("Test Remove stockItem with success case.")
    @Test
    void testRemoveItemsFromStockWithoutSerial() throws InputErrorException {
        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("348181")
            .itemSerialType(ItemDetailType.NONE)
            .build());

        // test data to insert to DB.
        final var stockItem = StockItem.builder()
            .itemNumber("348181")
            .added(LocalDateTime.now())
            .currentValue(BigDecimal.valueOf(1500))
            .storeId(7878)
            .costPrice(BigDecimal.valueOf(1350))
            .location(LocationType.IN_STORE)
            .status(StatusType.SELLABLE)
            .build();

        var stockItemEvent = StockItemEvent.builder()
            .stockItem(stockItem)
            .event(ItemEventType.ITEM_MOVED_TO_IN_STORE_STOCK)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .build();
        stockItem.getItemEvents().add(stockItemEvent);

        StockItem dbStockItem = createStockItem(stockItem);

        reservationService.createSoftReservation(CreateSoftReservationRequest.builder()
            .rootReference("bfa63a1d-e492-4d0b-990a-0aa18eb547c3")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("348181")
                .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
                .build()))
            .build());

        final var request = RemoveItemsRequest.builder()
            .storeId(7878)
            .rootReference("bfa63a1d-e492-4d0b-990a-0aa18eb547c3")
            .quoteNumber("12345678")
            .shipmentTrackingId("c1d33444-5971-4452-80c1-0a3b4247cd86")
            .items(List.of(RemoveItem.builder()
                .itemNumber("348181")
                .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
                .shipmentStatus(ShipmentItemStatus.COLLECTED_IN_STORE)
                .build()
            )).build();

        var responseEntity = template.exchange("/v1/stock-item", HttpMethod.DELETE, new HttpEntity<>(request), RemoveItemsResponse.class);
        var response = responseEntity.getBody();
        assertThat(response).isNotNull();
        assertThat(response.getMessage()).isEqualTo("Items removed successfully");
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        StockItem updatedStockItem = stockItemRepository.findById(dbStockItem.getId()).orElseThrow();
        assertNotNull(updatedStockItem.getRemoved());
        // Test ItemEventTable new row with EventType, EventKey and Event value ie, root reference.
        List<StockItemEvent> itemEvents = updatedStockItem.getItemEvents();
        List<ItemEventType> itemEventTypes = itemEvents.stream().map(StockItemEvent::getEvent).toList();
        List<ItemEventKeyType> itemEventKeys = itemEvents.stream().map(StockItemEvent::getKey).toList();
        List<ItemEventKeyType> secondaryKeys = itemEvents.stream().map(StockItemEvent::getSecondaryKey).toList();
        List<String> itemEventValues = itemEvents.stream().map(StockItemEvent::getValue).toList();
        List<String> secondaryValues = itemEvents.stream().map(StockItemEvent::getSecondaryValue).toList();

        assertTrue(itemEventTypes.contains(ItemEventType.ITEM_COLLECTED_IN_STORE));
        assertTrue(itemEventKeys.contains(ItemEventKeyType.QUOTE_NUMBER));
        assertTrue(secondaryKeys.contains(ItemEventKeyType.ORDER_ID));
        //checking quoteNumber value
        assertTrue(itemEventValues.contains("12345678"));
        //checking order id value
        assertTrue(secondaryValues.contains("bfa63a1d-e492-4d0b-990a-0aa18eb547c3"));
    }

    @DisplayName("Test Remove StockItem with input error on missing or invalid required fields")
    @Test
    void testRemoveItemsFromStockWithError() {
        final var request = RemoveItemsRequest.builder()
            .storeId(7878)
            .rootReference("bfa63a1d-e492-4d0b-990a-0aa18eb547c2")
            .shipmentTrackingId("c1d33444-5971-4452-80c1-0a3b4247cd86")
            .items(List.of(RemoveItem.builder()
                .itemNumber("348180")
                .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
                .shipmentStatus(ShipmentItemStatus.COLLECTED_IN_STORE)
                .serialDetail(List.of(SerialDetail.builder()
                    .type(ItemDetailType.IMEI)
                    .value("352986116114619")
                    .build()
                ))
                .build()
            )).build();


        var responseEntity = template.exchange("/v1/stock-item", HttpMethod.DELETE, new HttpEntity<>(request), RemoveItemsResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);
        assertEquals(Result.INPUT_ERROR, response.getResult());
    }

    @DisplayName("Test Return StockItem with input error on missing or invalid required fields")
    @Test
    void testReturnItemsFromStockWithError() {

        var request = ReturnItemsRequest.builder()
            .storeId(7878)
            .returnType(ItemReturnEnums.ReturnType.STORE_RETURN)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.OWNED)
            .returnStatus(ItemReturnEnums.ReturnStatus.REJECTED)
            .returnReason(ItemReturnEnums.ReturnReason.UPGRADE)
            .reference("bfa63a1d-e492-4d0b-990a-0aa18eb547c2")
            .items(List.of(Item.builder()
                .itemNumber("348180")
                .serialDetail(List.of(SerialDetail.builder()
                    .type(ItemDetailType.IMEI)
                    .value("352986116114619")
                    .build()))
                .build()
            )).build();
        var responseEntity = template.exchange("/v1/return-item", HttpMethod.POST, new HttpEntity<>(request), ReturnItemsResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);
        assertEquals(Result.INPUT_ERROR, response.getResult());
        assertEquals("Invalid input, EquipmentType: " + ItemReturnEnums.ReturnEquipmentType.OWNED + " ReturnStatus:" + ItemReturnEnums.ReturnStatus.REJECTED, response.getMessage());
    }

    StockItem createStockItem(final StockItem stockItem) {
        return stockItemRepository.save(stockItem);
    }
}
