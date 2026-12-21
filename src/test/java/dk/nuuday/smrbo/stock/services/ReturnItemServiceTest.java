package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.EnableTestcontainers;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.handlers.ReturnItemRequestHandler;
import dk.nuuday.smrbo.stock.helper.ReturnItemServiceMocks;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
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
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@AutoConfigureObservability
@EnableTestcontainers
class ReturnItemServiceTest {
    @Autowired
    private TestRestTemplate template;

    @Autowired
    private StockItemRepository stockItemRepository;
    @Autowired
    private StockItemDetailRepository stockItemDetailRepository;
    @Autowired
    private StockItemEventRepository stockItemEventRepository;
    @Autowired
    private ReturnItemService returnItemService;
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;
    @Autowired
    private ReservationService reservationService;
    @Autowired
    private ReturnItemRequestHandler returnItemRequestHandler;

    @BeforeEach
    void cleanup() {
        stockItemRepository.deleteAll();
        stockItemDetailRepository.deleteAll();
        stockItemEventRepository.deleteAll();
        itemDetailsRepository.deleteAll();
    }

    @DisplayName("Test return Item, missing stock item details.")
    @Test
    void returnToStoreWithNoStockItemDetails() throws Exception {
        // Mock the Iris item service to return the expected item
        mockIrisItemGet("348180");

        // Save the item detail in the repository
        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("348180")
            .description("Item 348180")
            .costPrice(BigDecimal.valueOf(48.15))
            .build());

        var request = ReturnItemsRequest.builder()
            .storeId(7878)
            .returnType(ItemReturnEnums.ReturnType.STORE_RETURN)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.OWNED)
            .returnStatus(ItemReturnEnums.ReturnStatus.ACCEPTED_IN_STOCK)
            .returnReason(ItemReturnEnums.ReturnReason.UPGRADE)
            .rootReference("bfa63a1d-e492-4d0b-990a-0aa18eb547c2")
            .items(List.of(Item.builder()
                .itemNumber("348180")
                .serialDetail(List.of(SerialDetail.builder()
                    .type(ItemDetailType.IMEI)
                    .value("352986116114619")
                    .build()))
                .reference("cfa63a1d-e492-4d0b-990a-0aa18eb547b2")
                .build()
            )).build();

        var response = returnItemService.returnViaStore(request);


        assertNotNull(response);
        assertEquals(Result.SUCCESS, response.getResult());
        assertEquals(1, response.getItems().size());

        var stockItemId = response.getItems().get(0).getItemNumber();
        StockItem dbStockItem = stockItemRepository.findAllByItemItemNumberIn(List.of(stockItemId)).get(0);

        assertNotNull(dbStockItem);
        assertEquals(7878, dbStockItem.getStoreId());
        assertEquals("348180", dbStockItem.getItemNumber());
        assertEquals(BigDecimal.valueOf(48.15), dbStockItem.getCostPrice());
        assertThat(dbStockItem.getCurrentValue()).isZero();
        assertThat(dbStockItem.getStatus()).isEqualTo(StatusType.VISITATION);
        assertEquals(LocationType.BACK_ROOM, dbStockItem.getLocation());
        assertNull(dbStockItem.getRemoved());

        assertNotNull(dbStockItem.getItemDetails());
        assertEquals(1, dbStockItem.getItemDetails().size());
        StockItemDetail dbStockItemDetail = dbStockItem.getItemDetails().get(0);
        assertEquals(ItemDetailType.IMEI, dbStockItemDetail.getDetail());
        assertEquals("352986116114619", dbStockItemDetail.getValue());

        assertNotNull(dbStockItem.getItemEvents());
        assertEquals(2, dbStockItem.getItemEvents().size());
        StockItemEvent itemEvent = dbStockItem.getItemEvents().get(1);
        assertEquals(ItemEventType.OWNED_ITEM_RETURNED_BY_CUSTOMER, itemEvent.getEvent());
        assertEquals(ItemEventKeyType.TICKET_ID, itemEvent.getKey());
       // assertEquals("bfa63a1d-e492-4d0b-990a-0aa18eb547c2", itemEvent.getValue());
    }
    @DisplayName("Test return Item, with stock item present.")
    @Test
    void returnToStoreWithStockItemDetails() throws Exception {
        mockIrisItemGet("348180");

        final var stockItem = StockItem.builder()
            .itemNumber("348180")
            .added(LocalDateTime.now())
            .currentValue(BigDecimal.valueOf(1300))
            .storeId(7878)
            .costPrice(BigDecimal.valueOf(1350))
            .location(LocationType.IN_STORE)
            .status(StatusType.SELLABLE)
            .build();

        final var stockItemDetail1 = StockItemDetail.builder()
            .stockItem(stockItem)
            .detail(ItemDetailType.IMEI)
            .value("352986116114619")
            .updatedAt(LocalDateTime.now())
            .build();
        stockItem.getItemDetails().add(stockItemDetail1);

        final var stockItemDetail2 = StockItemDetail.builder()
            .stockItem(stockItem)
            .detail(ItemDetailType.IMEI2)
            .value("352986116114620")
            .updatedAt(LocalDateTime.now())
            .build();
        stockItem.getItemDetails().add(stockItemDetail2);

        final var stockItemDetail3 = StockItemDetail.builder()
            .stockItem(stockItem)
            .detail(ItemDetailType.SERIALNO)
            .value("90762-BFACYF4Q900453")
            .updatedAt(LocalDateTime.now())
            .build();
        stockItem.getItemDetails().add(stockItemDetail3);

        var stockItemEvent = StockItemEvent.builder()
            .stockItem(stockItem)
            .event(ItemEventType.ITEM_MOVED_TO_IN_STORE_STOCK)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .build();
        stockItem.getItemEvents().add(stockItemEvent);

        stockItemRepository.save(stockItem);

        reservationService.createSoftReservation(CreateSoftReservationRequest.builder()
            .rootReference("bfa63a1d-e492-4d0b-990a-0aa18eb547c2")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("348180")
                .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
                .build()))
            .build());

        final var removeItemsRequest = RemoveItemsRequest.builder()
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
                        .build(),
                    SerialDetail.builder()
                        .type(ItemDetailType.IMEI2)
                        .value("352986116114620")
                        .build(),
                    SerialDetail.builder()
                        .type(ItemDetailType.SERIALNO)
                        .value("90762-BFACYF4Q900453")
                        .build()))
                .build()
            )).build();
        // Remove item from stock
        removeItemFromStock(removeItemsRequest);

        //Return item to stock
        var request = ReturnItemsRequest.builder()
            .storeId(7878)
            .returnType(ItemReturnEnums.ReturnType.STORE_RETURN)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.OWNED)
            .rootReference("bfa63a1d-e492-4d0b-990a-0aa18eb547c2")
            .items(List.of(Item.builder()
                .itemNumber("348180")
                .serialDetail(List.of(
                    SerialDetail.builder()
                        .type(ItemDetailType.IMEI)
                        .value("352986116114619")
                        .build(),
                    SerialDetail.builder()
                        .type(ItemDetailType.IMEI2)
                        .value("352986116114620")
                        .build(),
                    SerialDetail.builder()
                        .type(ItemDetailType.SERIALNO)
                        .value("90762/BFACYF4Q900453")
                        .build()))
                .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
                .returnStatus(ItemReturnEnums.ReturnStatus.ACCEPTED_IN_STOCK)
                .returnReason(ItemReturnEnums.ReturnReason.UPGRADE)
                .build()
            )).build();

        var response = returnItemService.returnViaStore(request);

        // Validate the response
        assertNotNull(response);
        assertEquals(Result.SUCCESS, response.getResult());
        assertEquals("Items Returned Successful", response.getMessage());
        assertNotNull(response.getItems());
        assertEquals(1, response.getItems().size());

        var stockItemId = response.getItems().get(0).getItemNumber();
        StockItem dbStockItem = stockItemRepository.findAllByItemItemNumberIn(List.of(stockItemId)).get(0);


        assertNotNull(dbStockItem);
        assertEquals(7878, dbStockItem.getStoreId());
        assertEquals("348180", dbStockItem.getItemNumber());
        assertEquals(BigDecimal.valueOf(1350.00).setScale(2), dbStockItem.getCostPrice());
        assertEquals(StatusType.VISITATION, dbStockItem.getStatus());
        assertThat(dbStockItem.getCurrentValue()).isZero();
        assertEquals(LocationType.BACK_ROOM, dbStockItem.getLocation());
        assertNull(dbStockItem.getRemoved());


        assertNotNull(dbStockItem.getItemDetails());
        assertEquals(3, dbStockItem.getItemDetails().size());
        StockItemDetail dbStockItemDetail1 = dbStockItem.getItemDetails().get(0);
        StockItemDetail dbStockItemDetail2 = dbStockItem.getItemDetails().get(1);
        StockItemDetail dbStockItemDetail3 = dbStockItem.getItemDetails().get(2);

        assertEquals(ItemDetailType.IMEI, dbStockItemDetail1.getDetail());
        assertEquals("352986116114619", dbStockItemDetail1.getValue());
        assertEquals(ItemDetailType.IMEI2, dbStockItemDetail2.getDetail());
        assertEquals("352986116114620", dbStockItemDetail2.getValue());
        assertEquals(ItemDetailType.SERIALNO, dbStockItemDetail3.getDetail());
        assertEquals("90762-BFACYF4Q900453", dbStockItemDetail3.getValue());


        assertNotNull(dbStockItem.getItemEvents());
        assertEquals(4, dbStockItem.getItemEvents().size());
        StockItemEvent itemEvent = dbStockItem.getItemEvents().get(3);

        assertEquals(ItemEventType.OWNED_ITEM_RETURNED_BY_CUSTOMER, itemEvent.getEvent());
        assertEquals(ItemEventKeyType.TICKET_ID, itemEvent.getKey());
     //   assertEquals("bfa63a1d-e492-4d0b-990a-0aa18eb547c2", itemEvent.getValue());
    }

    private void mockIrisItemGet(final String itemNumber) throws IOException {
        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber(itemNumber)
            .description("Item " + itemNumber)
            .build());
        stubFor(get(urlEqualTo("/mockIris/v1/stock-item/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/" + itemNumber + ".json"))));
    }

    private String getResponse(final String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)));
    }

    private void removeItemFromStock(RemoveItemsRequest request) {
        var responseEntity = template.exchange("/v1/stock-item", HttpMethod.DELETE, new HttpEntity<>(request), RemoveItemsResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
    }
}
