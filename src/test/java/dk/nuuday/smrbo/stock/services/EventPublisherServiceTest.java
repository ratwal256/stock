package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.events.stock.AbstractStockEvent;
import dk.nuuday.smrbo.events.stock.ItemRemoveEvent;
import dk.nuuday.smrbo.events.stock.ItemReturnEvent;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.EnableTestcontainers;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.helper.TestMessageQueue;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.ItemReservation;
import dk.nuuday.smrbo.stock.model.item.RemoveItem;
import dk.nuuday.smrbo.stock.model.item.RemoveItemsRequest;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;


@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
class EventPublisherServiceTest {
    @Autowired
    private ReturnItemService returnItemService;
    @Autowired
    private StockRemoveService stockRemoveService;
    @Autowired
    private StockItemRepository stockItemRepository;
    @Autowired
    private StockItemDetailRepository stockItemDetailRepository;
    @Autowired
    private StockItemEventRepository stockItemEventRepository;
    private final TestMessageQueue kafkaTestService = TestMessageQueue.getInstance();
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;
    @Autowired
    private ReservationService reservationService;

    @BeforeEach
    void cleanup() {
        stockItemRepository.deleteAll();
        stockItemDetailRepository.deleteAll();
        stockItemEventRepository.deleteAll();
        kafkaTestService.clear();

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("348180")
            .build()
        );
    }

    @Test
    void publishReturnItems() throws Exception {

        mockIrisFindItemByItemNumber("348180");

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
                    .reference("bfa63a1d-e492-4d0b-990a-0aa18eb547c2")
                .build()
            )).build();

        var response = returnItemService.returnViaStore(request);
        assertNotNull(response);
        assertEquals(Result.SUCCESS, response.getResult());
        assertEquals(1, response.getItems().size());

        var stockItemId = response.getItems().get(0).getItemNumber();
        StockItem dbStockItem = stockItemRepository.findAllByItemItemNumberIn(List.of(stockItemId)).get(0);
        assertNotNull(dbStockItem);

        AbstractStockEvent event = kafkaTestService.getEvent();
        assertInstanceOf(ItemReturnEvent.class, event);
        var value = (ItemReturnEvent) event;
        assertThat(request.getReference()).isEqualTo(value.getRootReference());
        assertThat(request.getEquipmentType().toString()).isEqualTo(value.getEquipmentType());
        assertThat(request.getReturnReason().toString()).isEqualTo(value.getReturnReason());
        assertThat(request.getReturnStatus().toString()).isEqualTo(value.getReturnStatus());
        assertThat(request.getReturnType().toString()).isEqualTo(value.getReturnType());
        assertThat(request.getStoreId()).isEqualTo(value.getStoreId());
        assertThat(value.getItems().size()).isEqualTo(1);

        var returnItem = value.getItems().get(0);
        assertThat(request.getItems().get(0).getItemNumber()).isEqualTo(returnItem.getItemNumber());
        assertThat(request.getItems().get(0).getSerialDetail().size()).isEqualTo(1);
        assertThat(request.getItems().get(0).getSerialDetail().get(0).getType().toString())
            .isEqualTo(returnItem.getSerialDetails().get(0).getType());
        assertThat(request.getItems().get(0).getSerialDetail().get(0).getValue())
            .isEqualTo(returnItem.getSerialDetails().get(0).getValue());
    }

    @Test
    void publishRemoveItems() throws Exception {

        // test data to insert to DB.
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
        stockItemRepository.save(stockItem);

        reservationService.createSoftReservation(CreateSoftReservationRequest.builder()
            .rootReference("bfa63a1d-e492-4d0b-990a-0aa18eb547c2")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("348180")
                .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
                .build()))
            .build());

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
        stockRemoveService.removeStockItem(request, "1122");
        AbstractStockEvent event = kafkaTestService.getEvent();
        assertInstanceOf(ItemRemoveEvent.class,  event);
        var value = (ItemRemoveEvent)  event;
        assertThat(request.getRootReference()).isEqualTo(value.getRootReference());
        assertThat(request.getShipmentTrackingId()).isEqualTo(value.getShipmentTrackingId());
        assertThat(request.getStoreId()).isEqualTo(value.getStoreId());

        assertThat(value.getItems().size()).isEqualTo(1);
        var returnItem = value.getItems().get(0);
        assertThat(request.getItems().get(0).getItemNumber()).isEqualTo(returnItem.getItemNumber());
        assertThat(request.getItems().get(0).getSerialDetail().size()).isEqualTo(1);
        assertThat(request.getItems().get(0).getSerialDetail().get(0).getType().toString())
            .isEqualTo(returnItem.getSerialDetail().get(0).getType());
        assertThat(request.getItems().get(0).getSerialDetail().get(0).getValue())
            .isEqualTo(returnItem.getSerialDetail().get(0).getValue());
        assertThat(request.getItems().get(0).getShipmentStatus().toString())
            .isEqualTo(returnItem.getShipmentStatus());
    }

    void mockIrisFindItemByItemNumber(final String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/stock-item/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(getResponse("src/test/resources/responses/iris/" + itemNumber + ".json"))));
    }

    private String getResponse(final String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)));
    }
}
