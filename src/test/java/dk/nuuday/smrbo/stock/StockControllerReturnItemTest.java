package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.returns.Item;
import dk.nuuday.smrbo.stock.model.returns.ItemReturnEnums;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsRequest;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsResponse;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.ReturnItemsRepository;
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
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
@AutoConfigureObservability
class StockControllerReturnItemTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private StockItemRepository stockItemRepository;
    @Autowired
    private StockItemDetailRepository stockItemDetailRepository;
    @Autowired
    private StockItemEventRepository stockItemEventRepository;
    @Autowired
    private ReturnItemsRepository returnItemsRepository;
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;

    @BeforeEach
    void cleanup() {
        stockItemRepository.deleteAll();
        stockItemDetailRepository.deleteAll();
        stockItemEventRepository.deleteAll();
        returnItemsRepository.deleteAll();

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("351299")
            .build()
        );

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("1234567890")
            .build()
        );
    }

    @Test
    void testReturnItemsNotSerialized() throws IOException {
        mockIrisFindItemByItemNumber("351299");
        var stockItem = StockItem.builder()
            .itemNumber("351299")
            .added(LocalDateTime.now())
            .currentValue(BigDecimal.ONE)
            .storeId(1)
            .status(StatusType.SELLABLE)
            .location(LocationType.IN_STORE)
            .removed(null)
            .costPrice(BigDecimal.ONE)
            .build();
        stockItemRepository.save(stockItem);
        var request = ReturnItemsRequest.builder()
            .storeId(1)
            .items(List.of(
                Item.builder()
                    .itemNumber("351299")
                    .reference("9876543210")
                    .returnStatus(ItemReturnEnums.ReturnStatus.TO_BE_SENT_TO_WAREHOUSE)
                    .returnReason(ItemReturnEnums.ReturnReason.DISCONNECT)
                    .build()
            ))
            .returnType(ItemReturnEnums.ReturnType.STORE_RETURN)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.RENTED)
            .callbackURL("https://www.bc.nutcracker.dk")
            .rootReference("1234567890")
            .build();

        var response = template.postForEntity("/v1/return-item", request, ReturnItemsResponse.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(Result.SUCCESS, response.getBody().getResult());
        assertEquals("Items Returned Successful", response.getBody().getMessage());
        var localStockItem = stockItemRepository.findAll();


        assertEquals(2, localStockItem.size());
        assertTrue(localStockItem.stream().anyMatch(e -> e.getStatus().equals(StatusType.PENDING_SHIPMENT)));
        assertTrue(localStockItem.stream().anyMatch(e -> e.getLocation().equals(LocationType.BACK_ROOM)));
        assertTrue(localStockItem.stream().anyMatch(e -> e.getRemoved() != null));
    }

    @Test
    @DisplayName("Test return rented item with store id -1")
    void testReturnRentedItemsStoreId() throws IOException {
        mockIrisFindItemByItemNumber("351299");
        var request = ReturnItemsRequest.builder()
            .storeId(-1)
            .items(List.of(
                Item.builder()
                    .itemNumber("351299")
                    .reference("9876543210")
                    .returnStatus(ItemReturnEnums.ReturnStatus.TRANSFERRED_TO_BACKOFFICE_CHECK)
                    .returnReason(ItemReturnEnums.ReturnReason.UPGRADE)
                    .build()
            ))
            .returnType(ItemReturnEnums.ReturnType.STORE_RETURN)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.RENTED)
            .callbackURL("https://www.bc.nutcracker.dk")
            .rootReference("1234567890")
            .build();
        var response = template.postForEntity("/v1/return-item", request, ReturnItemsResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(Result.SUCCESS, response.getBody().getResult());
        assertEquals("Items Returned Successful", response.getBody().getMessage());
        var localStockItem = stockItemRepository.findAll();
        var stockItemEventList = stockItemEventRepository.findAll();
        assertEquals(1, localStockItem.size());
        assertEquals(3, stockItemEventList.size());
        var savedReturnItem = localStockItem.getFirst();
        assertEquals(StatusType.DISCARDED, savedReturnItem.getStatus());
        assertEquals(LocationType.BACK_ROOM, savedReturnItem.getLocation());
        assertNotNull(savedReturnItem.getRemoved());
        assertEquals(7800, savedReturnItem.getStoreId());
    }

    @Test
    @DisplayName("Test return rented item with non serialized item")
    void testReturnRentedItemsNotSerialized() throws IOException {
        mockIrisFindItemByItemNumber("351299");
        var request = ReturnItemsRequest.builder()
            .storeId(1)
            .items(List.of(
                Item.builder()
                    .itemNumber("351299")
                    .reference("9876543210")
                    .returnStatus(ItemReturnEnums.ReturnStatus.TRANSFERRED_TO_BACKOFFICE_CHECK)
                    .returnReason(ItemReturnEnums.ReturnReason.UPGRADE)
                    .build()
            ))
            .returnType(ItemReturnEnums.ReturnType.STORE_RETURN)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.RENTED)
            .callbackURL("https://www.bc.nutcracker.dk")
            .rootReference("1234567890")
            .build();
        var response = template.postForEntity("/v1/return-item", request, ReturnItemsResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(Result.SUCCESS, response.getBody().getResult());
        assertEquals("Items Returned Successful", response.getBody().getMessage());
        var localStockItem = stockItemRepository.findAll();
        var stockItemEventList = stockItemEventRepository.findAll();
        assertEquals(1, localStockItem.size());
        assertEquals(3, stockItemEventList.size());
        var savedReturnItem = localStockItem.getFirst();
        assertEquals(StatusType.DISCARDED, savedReturnItem.getStatus());
        assertEquals(LocationType.BACK_ROOM, savedReturnItem.getLocation());
        assertNotNull(savedReturnItem.getRemoved());
        assertEquals(1, savedReturnItem.getStoreId());
    }

    @Test
    void testReturnItemRequestValidation() {
        var request = ReturnItemsRequest.builder()
            .storeId(1)
            .items(List.of(
                Item.builder()
                    .itemNumber("1234567890")
                    .serialDetail(List.of(
                        SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("123456789012345")
                            .build()
                    ))
                    .build()
            ))
            .returnStatus(ItemReturnEnums.ReturnStatus.TO_BE_SENT_TO_WAREHOUSE)
            .returnType(ItemReturnEnums.ReturnType.SHIPMENT_TO_WAREHOUSE)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.RENTED)
            .callbackURL("https://www.bc.nutcracker.dk")
            .returnReason(ItemReturnEnums.ReturnReason.DISCONNECT)
            .reference("1234567890")
            .customerName("")
            .build();

        var response = template.postForEntity("/v1/return-item", request, ReturnItemsResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(Result.INPUT_ERROR, response.getBody().getResult());
        assertEquals("QRCodeTypeRequired: QRCodeType is required when returnType is SHIPMENT_TO_WAREHOUSE and equipmentType RENTED, " +
                "addressRequired: Address is required when returnType is SHIPMENT_TO_WAREHOUSE and equipmentType RENTED, " +
                "customerNameRequired: CustomerName is required when returnType is SHIPMENT_TO_WAREHOUSE and equipmentType RENTED, " +
                "labelTypeRequired: LabelType is required when returnType is SHIPMENT_TO_WAREHOUSE and equipmentType RENTED, " +
                "subscriberIdRequired: SubscriberId is required when returnType is SHIPMENT_TO_WAREHOUSE and equipmentType RENTED, " +
                "warehouseIdRequired: WarehouseId is required when returnType is SHIPMENT_TO_WAREHOUSE",
            response.getBody().getMessage());
    }

    @Test
    @DisplayName("Test multiple return rented item")
    void testMultipleReturnRentedItems() throws IOException {
        mockIrisFindItemByItemNumber("351299");
        var request = ReturnItemsRequest.builder()
            .storeId(1)
            .items(List.of(
                Item.builder()
                    .itemNumber("351299")
                    .reference("9876543210")
                    .returnStatus(ItemReturnEnums.ReturnStatus.ACCEPTED_IN_STOCK)
                    .returnReason(ItemReturnEnums.ReturnReason.FAULTY_ITEM)
                    .build(),
                Item.builder()
                    .itemNumber("351299")
                    .reference("REQ-20250506-45678")
                    .returnStatus(ItemReturnEnums.ReturnStatus.ACCEPTED_IN_STOCK)
                    .returnReason(ItemReturnEnums.ReturnReason.FAULTY_ITEM)
                    .build()
            ))
            .returnType(ItemReturnEnums.ReturnType.STORE_RETURN)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.RENTED)
            .callbackURL("https://www.bc.nutcracker.dk")
            .rootReference("REQ-20250702-448691")
            .build();
        var response = template.postForEntity("/v1/return-item", request, ReturnItemsResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(Result.SUCCESS, response.getBody().getResult());
        assertEquals("Items Returned Successful", response.getBody().getMessage());
        var localStockItem = stockItemRepository.findAll();
        var stockItemEventList = stockItemEventRepository.findAll();
        assertEquals(2, localStockItem.size());
        assertEquals(6, stockItemEventList.size());
        assertEquals(ItemEventKeyType.ITEM_REF, stockItemEventList.get(1).getTertiaryKey());
        assertEquals("9876543210", stockItemEventList.get(1).getTertiaryValue());
        assertEquals(ItemEventKeyType.ITEM_REF, stockItemEventList.get(4).getTertiaryKey());
        assertEquals("REQ-20250506-45678", stockItemEventList.get(4).getTertiaryValue());

    }



   /* @Test
    void testMultipleReturnsWithSameReference() throws IOException {

        mockPostNordCreateReturnBooking();

        returnItemsRepository.save(ReturnItem.builder()
            .reference("1234567890")
            .build()
        );

        var request = ReturnItemsRequest.builder()
            .storeId(1)
            .items(List.of(
                Item.builder()
                    .itemNumber("351299")
                    .serialDetail(List.of(
                        SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("123456789012345")
                            .build()
                    ))
                    .build()
            ))
            .returnStatus(ItemReturnEnums.ReturnStatus.TO_BE_SENT_TO_WAREHOUSE)
            .returnType(ItemReturnEnums.ReturnType.SHIPMENT_TO_WAREHOUSE)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.RENTED)
            .callbackURL("https://www.bc.nutcracker.dk")
            .returnReason(ItemReturnEnums.ReturnReason.DISCONNECT)
            .address(Address.builder()
                .streets(List.of("Teglholmsgade 11, st. tv, Tune"))
                .city("København SV")
                .postalCode("2450")
                .build()
            )
            .rootReference("1234567890")
            .QRCodeType("PNG")
            .labelType("PDF")
            .customerEmailId("test@nuuday.dk")
            .customerName("Test Test")
            .subscriberId("1234567890")
            .warehouseId(1)
            .build();

        var response = template.postForEntity("/v1/return-item", request, ReturnItemsResponse.class);

        assertNotNull(response);
        assertNotNull(response.getBody());
        assertEquals(Result.SUCCESS, response.getBody().getResult());
        assertEquals("Warehouse notified about device return via POST", response.getBody().getMessage());
    }*/

    void mockPostNordCreateReturnBooking() throws IOException {
        stubFor(post(urlEqualTo("/mockPostnord/v1/postnord/shipment/book"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(getResponse("src/test/resources/responses/postnord/postnord_return_response.json"))));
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

   /* @Test
    void testReturnSerializedStockItem() {

        var stockItem = StockItem.builder()
            .itemNumber("9876543210")
            .added(LocalDateTime.now())
            .currentValue(BigDecimal.ONE)
            .storeId(9111)
            .status(StatusType.SELLABLE)
            .location(LocationType.REMOVED_FROM_STOCK)
            .removed(LocalDateTime.now())
            .costPrice(BigDecimal.ONE)
            .build();

        var stockItemDetail = StockItemDetail.builder()
            .stockItem(stockItem)
            .detail(ItemDetailType.IMEI)
            .value("987654321098765")
            .build();

        stockItemDetailRepository.save(stockItemDetail);
        stockItemRepository.save(stockItem);

        var request = ReturnItemsRequest.builder()
            .storeId(1)
            .items(List.of(
                Item.builder()
                    .itemNumber("1234567890")
                    .serialDetail(List.of(
                        SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("987654321098765")
                            .type(ItemDetailType.SERIALNO)
                            .value("SH987FT2Q")
                            .build()
                    ))
                    .build()
            ))
            .returnStatus(ItemReturnEnums.ReturnStatus.TO_BE_SENT_TO_WAREHOUSE)
            .returnType(ItemReturnEnums.ReturnType.STORE_RETURN)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.RENTED)
            .callbackURL("https://www.bc.nutcracker.dk")
            .returnReason(ItemReturnEnums.ReturnReason.DISCONNECT)
            .rootReference("1234567890")
            .build();

        var response = template.postForEntity("/v1/return-item", request, ReturnItemsResponse.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertSame(Result.SUCCESS, response.getBody().getResult());
        assertEquals("Items Returned Successful", response.getBody().getMessage());

        var localStockItem = stockItemDetailRepository.getStockItemDetailsByDetailInAndValueIn(List.of(ItemDetailType.IMEI), List.of("987654321098765")).get(0).getStockItem();

        assertEquals(StatusType.SELLABLE, localStockItem.getStatus());
        assertEquals(LocationType.REMOVED_FROM_STOCK, localStockItem.getLocation());
        assertThat(localStockItem.getItemDetails()).hasSize(1);
        assertThat(localStockItem.getItemDetails().getFirst().getDetail()).isEqualTo(ItemDetailType.IMEI);
    }*/
}
