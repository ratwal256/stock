package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AddItemRequest;
import dk.nuuday.smrbo.stock.model.item.AddItemResponse;
import dk.nuuday.smrbo.stock.model.item.AddNonSerialItemRequest;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.item.UpdateItemResponse;
import dk.nuuday.smrbo.stock.model.item.UpdateSerialItemRequest;
import dk.nuuday.smrbo.stock.model.item.UpdateStatusNonSerialItemRequest;
import dk.nuuday.smrbo.stock.model.item.VisitationItemResponse;
import dk.nuuday.smrbo.stock.model.returns.Item;
import dk.nuuday.smrbo.stock.model.returns.ItemReturnEnums;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsRequest;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsResponse;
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
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
@AutoConfigureObservability
public class ListVisitationItemsControllerTest {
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

    @BeforeEach
    void cleanup() throws IOException {
        mockGetStore(7878);
        mockFrontendNotification();
        stockItemRepository.deleteAll();
        stockItemDetailRepository.deleteAll();
        stockItemEventRepository.deleteAll();
        itemDetailsRepository.deleteAll();
    }

    public static void mockFrontendNotification() {
        stubFor(post(urlEqualTo("/mockFrontendNotifierService/send-to-store"))
            .withRequestBody(containing("payload"))
            .withRequestBody(containing("update"))
            .withRequestBody(containing("storeId"))
            .withRequestBody(containing("type"))
            .withRequestBody(containing("workTasks"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("OK")));
    }

   @DisplayName("Test item return as visitation status-NC scenario.")
    @Test
    void testReturnItemWithVisitationStatus() {

        createTestStockItem("602152", 7878, StatusType.SELLABLE, LocationType.IN_STORE, "123456789012345");

        var request = ReturnItemsRequest.builder()
            .storeId(7878)
            .items(List.of(
                Item.builder()
                    .itemNumber("602152")
                    .serialDetail(List.of(
                        SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("123456789012345")
                            .build()
                    ))
                    .reference("9876543210")
                    .returnStatus(ItemReturnEnums.ReturnStatus.TRANSFERRED_TO_BACKOFFICE_CHECK)
                    .returnReason(ItemReturnEnums.ReturnReason.CHANGE_OF_MIND)
                    .build()
            ))
            .returnType(ItemReturnEnums.ReturnType.STORE_RETURN)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.OWNED)
            .callbackURL("https://www.bc.nutcracker.dk")
            .rootReference("1234567890")
            .build();

        var response = template.postForEntity("/v1/return-item", request, ReturnItemsResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        var visitationResponse = template.getForEntity("/v1/management/stock-item/list-visitation?storeId=7878&page=0&size=10", VisitationItemResponse.class);
        assertEquals(HttpStatus.OK, visitationResponse.getStatusCode());
        var visitationList = visitationResponse.getBody();
        assertNotNull(visitationList);
        assertEquals("Items found.", visitationList.getMessage());
        var items = visitationList.getItems();
        assertEquals(1, items.size());
        var visitationItem = items.get(0);
        assertEquals("602152", visitationItem.getItemNumber());
        assertEquals(7878, visitationItem.getStoreId());
        assertEquals("YouSee Roskilde", visitationItem.getStoreName());
    }
    @DisplayName("Test serial item add with visitation status.")
    @Test
    void testAddSerialItemWithVisitationStatus() throws IOException {

        mockIrisProductCatalogGet("602152");
        mockIrisItemGet("602152");
        var request = AddItemRequest.builder()
            .item(dk.nuuday.smrbo.stock.model.item.Item.builder()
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
            .status(StatusType.VISITATION)
            .build();

        var responseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var visitationResponse = template.getForEntity("/v1/management/stock-item/list-visitation?storeId=7878&page=0&size=10", VisitationItemResponse.class);
        assertEquals(HttpStatus.OK, visitationResponse.getStatusCode());
        var visitationList = visitationResponse.getBody();
        assertNotNull(visitationList);
        assertEquals("Items found.", visitationList.getMessage());
        var items = visitationList.getItems();
        assertEquals(1, items.size());
        var visitationItem = items.get(0);
        assertEquals("602152", visitationItem.getItemNumber());
        assertEquals(7878, visitationItem.getStoreId());
        assertEquals("YouSee Roskilde", visitationItem.getStoreName());
    }

    @DisplayName("Test non serial item add with visitation status.")
    @Test
    void testAddNonSerialItemWithVisitationStatus() throws IOException {
        mockIrisProductCatalogGet("600948");
        var request = AddNonSerialItemRequest.builder()
            .itemCount(1)
            .storeId(7878)
            .itemNumber("600948")
            .event(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)
            .eventKey(ItemEventKeyType.SHIPMENT_ID)
            .eventValue("10000")
            .status(StatusType.VISITATION)
            .build();
        var responseEntity = template.exchange("/v1/management/stock-item-non-serial", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        var visitationResponse = template.getForEntity("/v1/management/stock-item/list-visitation?storeId=7878&page=0&size=10", VisitationItemResponse.class);
        assertEquals(HttpStatus.OK, visitationResponse.getStatusCode());
        var visitationList = visitationResponse.getBody();
        assertNotNull(visitationList);
        assertEquals("Items found.", visitationList.getMessage());
        var items = visitationList.getItems();
        assertEquals(1, items.size());
        var visitationItem = items.get(0);
        assertEquals("600948", visitationItem.getItemNumber());
        assertEquals(7878, visitationItem.getStoreId());
        assertEquals("YouSee Roskilde", visitationItem.getStoreName());
    }

    @DisplayName("Test serial item update with visitation status.")
    @Test
    void testUpdateSerialItemWithVisitationStatus() throws IOException {
        mockIrisProductCatalogGet("602152");
        mockIrisItemGet("602152");
        var request = AddItemRequest.builder()
            .item(dk.nuuday.smrbo.stock.model.item.Item.builder()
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
            .status(StatusType.SELLABLE)
            .build();

        var responseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var updateSerialRequest = UpdateSerialItemRequest.builder()
            .status(StatusType.VISITATION)
            .item(dk.nuuday.smrbo.stock.model.item.Item.builder()
                .itemNumber("602152")
                .serialDetail(
                    List.of(
                        SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("357590498856672").build()
                    )
                ).build())
            .eventKey(ItemEventKeyType.COMMENT)
            .eventValue("Item looks wrong.")
            .build();

        var updateItemResponse = template.exchange("/v1/management/stock-item/status/serial", HttpMethod.PUT, new HttpEntity<>(updateSerialRequest), UpdateItemResponse.class);
        assertEquals(HttpStatus.OK, updateItemResponse.getStatusCode());

        var visitationResponse = template.getForEntity("/v1/management/stock-item/list-visitation?storeId=7878&page=0&size=10", VisitationItemResponse.class);
        assertEquals(HttpStatus.OK, visitationResponse.getStatusCode());
        var visitationList = visitationResponse.getBody();
        assertNotNull(visitationList);
        assertEquals("Items found.", visitationList.getMessage());
        var items = visitationList.getItems();
        assertEquals(1, items.size());
        var visitationItem = items.get(0);
        assertEquals("602152", visitationItem.getItemNumber());
        assertEquals(7878, visitationItem.getStoreId());
        assertEquals("YouSee Roskilde", visitationItem.getStoreName());
        assertEquals("Item looks wrong.", visitationItem.getReason());
    }

    @DisplayName("Test serial item update with search input.")
    @Test
    void testVisitationStatusWithSearchInput() throws IOException {
        mockIrisProductCatalogGet("602152");
        mockIrisItemGet("602152");
        createItemDetail("602152", "iPhone 14 128GB Midnat");
        var request = AddItemRequest.builder()
            .item(dk.nuuday.smrbo.stock.model.item.Item.builder()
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
            .status(StatusType.SELLABLE)
            .build();

        var responseEntity = template.exchange("/v1/management/stock-item", HttpMethod.POST, new HttpEntity<>(request), AddItemResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var updateSerialRequest = UpdateSerialItemRequest.builder()
            .status(StatusType.VISITATION)
            .item(dk.nuuday.smrbo.stock.model.item.Item.builder()
                .itemNumber("602152")
                .serialDetail(
                    List.of(
                        SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("357590498856672").build()
                    )
                ).build())
            .eventKey(ItemEventKeyType.COMMENT)
            .eventValue("Item looks wrong.")
            .build();

        var updateItemResponse = template.exchange("/v1/management/stock-item/status/serial", HttpMethod.PUT, new HttpEntity<>(updateSerialRequest), UpdateItemResponse.class);
        assertEquals(HttpStatus.OK, updateItemResponse.getStatusCode());

        var visitationResponse = template.getForEntity("/v1/management/stock-item/list-visitation?searchInput=357590498856672&page=0&size=10", VisitationItemResponse.class);
        assertEquals(HttpStatus.OK, visitationResponse.getStatusCode());
        var visitationList = visitationResponse.getBody();
        assertNotNull(visitationList);
        assertEquals("Items found.", visitationList.getMessage());
        var items = visitationList.getItems();
        assertEquals(1, items.size());
        var visitationItem = items.get(0);
        assertEquals("602152", visitationItem.getItemNumber());
        assertEquals("iPhone 14 128GB Midnat", visitationItem.getItemDetails().getDescription());
        assertEquals(7878, visitationItem.getStoreId());
        assertEquals("YouSee Roskilde", visitationItem.getStoreName());
        assertEquals("Item looks wrong.", visitationItem.getReason());

        visitationResponse = template.getForEntity("/v1/management/stock-item/list-visitation?searchInput=602152&page=0&size=10", VisitationItemResponse.class);
        assertEquals(HttpStatus.OK, visitationResponse.getStatusCode());
        visitationList = visitationResponse.getBody();
        assertNotNull(visitationList);
        assertEquals("Items found.", visitationList.getMessage());
        items = visitationList.getItems();
        assertEquals(1, items.size());
        visitationItem = items.get(0);
        assertEquals("602152", visitationItem.getItemNumber());
        assertEquals("iPhone 14 128GB Midnat", visitationItem.getItemDetails().getDescription());
        assertEquals(7878, visitationItem.getStoreId());
        assertEquals("YouSee Roskilde", visitationItem.getStoreName());
        assertEquals("Item looks wrong.", visitationItem.getReason());


        visitationResponse = template.getForEntity("/v1/management/stock-item/list-visitation?searchInput=602152&page=0&size=10", VisitationItemResponse.class);
        assertEquals(HttpStatus.OK, visitationResponse.getStatusCode());
        visitationList = visitationResponse.getBody();
        assertNotNull(visitationList);
        assertEquals("Items found.", visitationList.getMessage());
        items = visitationList.getItems();
        assertEquals(1, items.size());
        visitationItem = items.get(0);
        assertEquals("602152", visitationItem.getItemNumber());
        assertEquals("iPhone 14 128GB Midnat", visitationItem.getItemDetails().getDescription());
        assertEquals(7878, visitationItem.getStoreId());
        assertEquals("YouSee Roskilde", visitationItem.getStoreName());
        assertEquals("Item looks wrong.", visitationItem.getReason());
        assertEquals("194253408161", visitationItem.getItemDetails().getEan());

        visitationResponse = template.getForEntity("/v1/management/stock-item/list-visitation?searchInput=iPhone 14 128GB Midnat&page=0&size=10", VisitationItemResponse.class);
        assertEquals(HttpStatus.OK, visitationResponse.getStatusCode());
        visitationList = visitationResponse.getBody();
        assertNotNull(visitationList);
        assertEquals("Items found.", visitationList.getMessage());
        items = visitationList.getItems();
        assertEquals(1, items.size());
        visitationItem = items.get(0);
        assertEquals("602152", visitationItem.getItemNumber());
        assertEquals("iPhone 14 128GB Midnat", visitationItem.getItemDetails().getDescription());
        assertEquals(7878, visitationItem.getStoreId());
        assertEquals("YouSee Roskilde", visitationItem.getStoreName());
        assertEquals("Item looks wrong.", visitationItem.getReason());
        assertEquals("194253408161", visitationItem.getItemDetails().getEan());
        assertEquals("iPhone 14 128GB Midnat", visitationItem.getItemDetails().getDescription());
    }

    @DisplayName("Test non serial item update with visitation status.")
    @Test
    void testUpdateNonSerialItemWithVisitationStatus() throws IOException {
        mockIrisProductCatalogGet("344743");
        var request = AddNonSerialItemRequest.builder()
            .itemCount(1)
            .storeId(7878)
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
            .storeId(7878)
            .fromStatus(StatusType.SELLABLE)
            .toStatus(StatusType.VISITATION)
            .itemCount(1)
            .eventKey(ItemEventKeyType.COMMENT)
            .eventValue("Item looks wrong.")
            .build();
        var updateNonSerialResponse = template.exchange("/v1/management/stock-item/status/non-serial", HttpMethod.PUT, new HttpEntity<>(updateRequest), UpdateItemResponse.class);
        assertEquals(HttpStatus.OK, updateNonSerialResponse.getStatusCode());

        var visitationResponse = template.getForEntity("/v1/management/stock-item/list-visitation?storeId=7878&page=0&size=10", VisitationItemResponse.class);
        assertEquals(HttpStatus.OK, visitationResponse.getStatusCode());
        var visitationList = visitationResponse.getBody();
        assertNotNull(visitationList);
        assertEquals("Items found.", visitationList.getMessage());
        var items = visitationList.getItems();
        assertEquals(1, items.size());
        var visitationItem = items.get(0);
        assertEquals("344743", visitationItem.getItemNumber());
        assertEquals(7878, visitationItem.getStoreId());
        assertEquals("YouSee Roskilde", visitationItem.getStoreName());
        assertEquals("Item looks wrong.", visitationItem.getReason());
        assertEquals("Scale Kabel for Spa112/ RJ11 6/4 - RJ11 6/4 1:1 3meter", visitationItem.getItemDetails().getDescription());

    }

    @DisplayName("Test visitation status without store .")
    @Test
    void testUpdateNonSerialItemWithVisitationStatusWithoutStore() throws IOException {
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
            .itemCount(1)
            .storeId(7878)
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
            .storeId(7878)
            .fromStatus(StatusType.SELLABLE)
            .toStatus(StatusType.VISITATION)
            .itemCount(1)
            .eventKey(ItemEventKeyType.COMMENT)
            .eventValue("Item looks wrong.")
            .build();
        var updateNonSerialResponse = template.exchange("/v1/management/stock-item/status/non-serial", HttpMethod.PUT, new HttpEntity<>(updateRequest), UpdateItemResponse.class);
        assertEquals(HttpStatus.OK, updateNonSerialResponse.getStatusCode());

        var visitationResponse = template.getForEntity("/v1/management/stock-item/list-visitation?page=0&size=10", VisitationItemResponse.class);
        assertEquals(HttpStatus.OK, visitationResponse.getStatusCode());
        var visitationList = visitationResponse.getBody();
        assertNotNull(visitationList);
        assertEquals("Items found.", visitationList.getMessage());
        var items = visitationList.getItems();
        assertEquals(1, items.size());
        var visitationItem = items.get(0);
        assertEquals("344743", visitationItem.getItemNumber());
        assertEquals(7878, visitationItem.getStoreId());
        assertEquals("YouSee Roskilde", visitationItem.getStoreName());
        assertEquals("Item looks wrong.", visitationItem.getReason());
    }

   /* @DisplayName("Test item return as visitation with reason status-NC scenario.")
    @Test
    void testReturnItemWithVisitationAndReasonStatus() throws IOException {
        createTestStockItem("602152", 7878, StatusType.SELLABLE, LocationType.IN_STORE, "123456789012345");
        mockIrisProductCatalogGet("602152");
        mockIrisItemGet("602152");
        var request1 = ReturnItemsRequest.builder()
            .storeId(7878)
            .items(List.of(
                Item.builder()
                    .itemNumber("602152")
                    .serialDetail(List.of(
                        SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("123456789012345")
                            .build()
                    ))
                    .build()
            ))
            .returnStatus(ItemReturnEnums.ReturnStatus.TRANSFERRED_TO_BACKOFFICE_CHECK)
            .returnType(ItemReturnEnums.ReturnType.STORE_RETURN)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.OWNED)
            .callbackURL("https://www.bc.nutcracker.dk")
            .returnReason(ItemReturnEnums.ReturnReason.CHANGE_OF_MIND)
            .rootReference(UUID.randomUUID().toString())
            .build();

        var request2 = ReturnItemsRequest.builder()
            .storeId(7878)
            .items(List.of(
                Item.builder()
                    .itemNumber("602152")
                    .serialDetail(List.of(
                        SerialDetail.builder()
                            .type(ItemDetailType.IMEI)
                            .value("1234567890123456")
                            .build()
                    ))
                    .build()
            ))
            .returnStatus(ItemReturnEnums.ReturnStatus.TRANSFERRED_TO_BACKOFFICE_CHECK)
            .returnType(ItemReturnEnums.ReturnType.STORE_RETURN)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.OWNED)
            .callbackURL("https://www.bc.nutcracker.dk")
            .returnReason(ItemReturnEnums.ReturnReason.FAULTY_ITEM)
            .rootReference(UUID.randomUUID().toString())
            .build();

        var response = template.postForEntity("/v1/return-item", request1, ReturnItemsResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        var response2 = template.postForEntity("/v1/return-item", request2, ReturnItemsResponse.class);
        assertEquals(HttpStatus.OK, response2.getStatusCode());

        var visitationResponse = template.getForEntity("/v1/management/stock-item/list-visitation?storeId=7878&reason=CHANGE_OF_MIND&page=0&size=10", VisitationItemResponse.class);
        assertEquals(HttpStatus.OK, visitationResponse.getStatusCode());
        var visitationList = visitationResponse.getBody();
        assertNotNull(visitationList);
        assertEquals("Items found.", visitationList.getMessage());
        var items = visitationList.getItems();
        assertEquals(1, items.size());
        var visitationItem = items.get(0);
        assertEquals("602152", visitationItem.getItemNumber());
        assertEquals(7878, visitationItem.getStoreId());
        assertEquals("CHANGE_OF_MIND", visitationItem.getReason());
        assertEquals("YouSee Roskilde", visitationItem.getStoreName());
    }*/

    private void createTestStockItem(String itemNumber, Integer storeId, StatusType statusType, LocationType locationType, String imeiValue) {

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber(itemNumber)
            .build());

        var stockItem = StockItem.builder()
            .itemNumber(itemNumber)
            .added(LocalDateTime.now())
            .currentValue(BigDecimal.ONE)
            .storeId(storeId)
            .status(statusType)
            .location(locationType)
            .removed(LocalDateTime.now())
            .costPrice(BigDecimal.ONE)
            .build();

        var stockItemDetail = StockItemDetail.builder()
            .stockItem(stockItem)
            .detail(ItemDetailType.IMEI)
            .value(imeiValue)
            .build();

        stockItemDetailRepository.save(stockItemDetail);
        stockItemRepository.save(stockItem);
    }


    private void createItemDetail(String itemNumber, String description) {
        var itemDetail = ItemDetail.builder()
            .itemNumber(itemNumber)
            .costPrice(BigDecimal.valueOf(100))
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("RA09")
            .estimatedDeliveryDate(LocalDateTime.now())
            .itemSerialType(ItemDetailType.NONE)
            .description(description)
            .ean("11223344")
            .build();
        itemDetailsRepository.save(itemDetail);
    }

    private void mockIrisProductCatalogGet(final String itemNumber) throws IOException {
        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber(itemNumber)
            .build());
        stubFor(get(urlEqualTo("/mockIris/v1/item-catalog/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/product-catalog-" + itemNumber + ".json"))));
    }

    private void mockGetStore(Integer storeId) throws IOException {
        stubFor(get(urlEqualTo("/mockStore/v1/store/" + storeId))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/store/store-" + storeId + ".json"))));
    }

    private void mockIrisItemGet(final String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/stock-item/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/" + itemNumber + ".json"))));
    }

    private String getResponse(final String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)));
    }
}
