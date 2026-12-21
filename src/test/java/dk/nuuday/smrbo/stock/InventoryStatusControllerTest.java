package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.EanOverride;
import dk.nuuday.smrbo.stock.entities.InventoryStatusItem;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.ItemGroup;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.inventory.CompleteInventoryStatusRequest;
import dk.nuuday.smrbo.stock.model.inventory.ConfigureInventoryStatusResponse;
import dk.nuuday.smrbo.stock.model.inventory.GetInventoryStatusItemsResponse;
import dk.nuuday.smrbo.stock.model.inventory.InventoryItemCategory;
import dk.nuuday.smrbo.stock.model.inventory.InventoryScanResponse;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusItemCountChangeResponse;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusResponse;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusSummary;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusType;
import dk.nuuday.smrbo.stock.model.inventory.ItemGroupSummary;
import dk.nuuday.smrbo.stock.model.inventory.ItemNumberSummary;
import dk.nuuday.smrbo.stock.model.inventory.ListInventoryStatusResponse;
import dk.nuuday.smrbo.stock.model.inventory.Status;
import dk.nuuday.smrbo.stock.model.inventory.StatusScanResult;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.repositories.EanOverrideRepository;
import dk.nuuday.smrbo.stock.repositories.InventoryStatusItemRepository;
import dk.nuuday.smrbo.stock.repositories.InventoryStatusRepository;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.ItemGroupRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemDetailRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.StockItemService;
import org.codehaus.plexus.util.StringUtils;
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
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.testcontainers.shaded.org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
@AutoConfigureObservability
class InventoryStatusControllerTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private ItemGroupRepository itemGroupRepository;
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;
    @Autowired
    private InventoryStatusRepository inventoryStatusRepository;
    @Autowired
    private StockItemService stockItemService;
    @Autowired
    private InventoryStatusItemRepository inventoryStatusItemRepository;
    @Autowired
    private StockItemRepository stockItemRepository;
    @Autowired
    private StockItemDetailRepository stockItemDetailRepository;
    @Autowired
    private EanOverrideRepository eanOverrideRepository;

    @BeforeEach
    void cleanup() {
        itemDetailsRepository.deleteAll();
        itemGroupRepository.deleteAll();
        inventoryStatusRepository.deleteAll();
        inventoryStatusItemRepository.deleteAll();
        stockItemDetailRepository.deleteAll();
        stockItemRepository.deleteAll();
    }

    @Test
    @DisplayName("Test migration feature of scan endpoint to help add serialnumber to items that are missing them")
    void addSerialNumberToItemsMissingThem() throws IOException {
        mockGetStore(7878);
        mockFrontendNotification();
        mockIrisProductCatalogGet("602152");
        mockIrisProductCatalogGetEan("194253408161");

        var itemDetail = ItemDetail.builder()
            .itemNumber("602152")
            .description("iPhone 14")
            .ean("194253408161")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("RA09")
            .productType("Terminals")
            .itemSerialType(ItemDetailType.IMEI)
            .costPrice(BigDecimal.valueOf(5000))
            .build();
        itemDetailsRepository.save(itemDetail);

        var stockItem = stockItemService.createStockItem("602152", 7878, BigDecimal.valueOf(1234));
        stockItemService.createStockItemDetail(stockItem, SerialDetail.builder()
            .value(" ")
            .type(ItemDetailType.IMEI)
            .build());
        stockItemService.saveStockItemEntity(stockItem);

        stockItem = stockItemService.createStockItem("602152", 7878, BigDecimal.valueOf(1234));
        stockItemService.createStockItemDetail(stockItem, SerialDetail.builder()
            .value(" ")
            .type(ItemDetailType.IMEI)
            .build());
        stockItemService.saveStockItemEntity(stockItem);

        stockItem = stockItemService.createStockItem("602152", 7878, BigDecimal.valueOf(1234));
        stockItemService.createStockItemDetail(stockItem, SerialDetail.builder()
            .value(" ")
            .type(ItemDetailType.IMEI)
            .build());
        stockItemService.saveStockItemEntity(stockItem);

        stockItem = stockItemService.createStockItem("602152", 7878, BigDecimal.valueOf(1234));
        stockItemService.createStockItemDetail(stockItem, SerialDetail.builder()
            .value(" ")
            .type(ItemDetailType.IMEI)
            .build());
        stockItemService.saveStockItemEntity(stockItem);

        stockItem = stockItemService.createStockItem("602152", 7878, BigDecimal.valueOf(1234));
        stockItemService.createStockItemDetail(stockItem, SerialDetail.builder()
            .value("358513009612656")
            .type(ItemDetailType.IMEI)
            .build());
        stockItemService.saveStockItemEntity(stockItem);

        var responseEntity = template.exchange("/v1/inventory-status/7878?statusType=PARTIAL", HttpMethod.POST, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        ConfigureInventoryStatusResponse inventoryStatusResponse = responseEntity.getBody();
        assertThat(inventoryStatusResponse).isNotNull();
        var inventoryStatus = inventoryStatusResponse.getInventoryStatus();

        var addItemNumberResponse = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/item-number?itemNumber=602152", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertThat(addItemNumberResponse.getBody()).isNotNull();
        assertThat(addItemNumberResponse.getBody().getMessage()).isEqualTo("Item number added to inventory status");
        assertEquals(HttpStatus.OK, addItemNumberResponse.getStatusCode());
        assertThat(addItemNumberResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var createEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/create-partial", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        var createResponse = createEntity.getBody();
        assertThat(createResponse).isNotNull();
        assertThat(createResponse.getMessage()).isEqualTo("Creating partial inventory status");
        assertEquals(HttpStatus.OK, createEntity.getStatusCode());
        assertThat(createResponse).isNotNull();

        assertThat(createResponse.getResult()).isEqualTo(Result.SUCCESS);

        await()
            .until(() -> {
                var inventoryStatusEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId(), InventoryStatusSummary.class);
                assertEquals(HttpStatus.OK, inventoryStatusEntity.getStatusCode());
                var inventoryStatusSummary = inventoryStatusEntity.getBody();
                assertThat(inventoryStatusSummary).isNotNull();
                return inventoryStatusSummary.getStatus() == Status.CREATED;
            });

        // Begin the inventory status
        var beginEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/begin", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        var beginResponse = beginEntity.getBody();
        assertThat(beginResponse).isNotNull();
        assertThat(beginResponse.getMessage()).isEqualTo("Inventory status started");
        assertEquals(HttpStatus.OK, beginEntity.getStatusCode());
        assertThat(beginResponse).isNotNull();
        assertThat(beginResponse.getResult()).isEqualTo(Result.SUCCESS);

        // Get inventory status items for inventory and check that phone is there
        var inventoryStatusItemsEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/items?itemStatus=EXPECTED&page=0&size=10", GetInventoryStatusItemsResponse.class);
        assertThat(inventoryStatusItemsEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(inventoryStatusItemsEntity.getBody()).isNotNull();
        var inventoryStatusItems = inventoryStatusItemsEntity.getBody();
        assertThat(inventoryStatusItems).isNotNull();
        assertThat(inventoryStatusItems.getTotalNumberOfItems()).isEqualTo(5);
        var phone = inventoryStatusItems.getInventoryStatuses().get(1);
        assertThat(phone.getItemNumber()).isEqualTo("602152");
        assertThat(phone.getDescription()).isEqualTo("iPhone 14");
        assertThat(phone.getSerialType()).isEqualTo(ItemDetailType.IMEI);
        assertThat(phone.getSerialValue()).isEqualTo(" ");
        assertThat(phone.getQuantity()).isEqualTo(1);
        assertThat(phone.getCountedQuantity()).isZero();
        assertThat(phone.getCategory()).isEqualTo(InventoryItemCategory.TERMINALS);

        var scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/194253408161", HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        var scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.SCAN_IMEI_NO);

        eanOverrideRepository.save(EanOverride.builder()
            .ean("494253408161")
            .itemNumber("602152")
            .build());

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/494253408161?serialNumber=TEST086506", HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.INVALID_IMEI);

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/194253408161?serialNumber=TEST086506", HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.INVALID_IMEI);

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/194253408161?serialNumber=538886886086506", HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.ITEM_COUNTED);

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/194253408161?serialNumber=538886886086506", HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.ITEM_ALREADY_SCANNED);

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/194253408161?serialNumber=985734169442046", HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.ITEM_COUNTED);

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/194253408161?serialNumber=524625319197704", HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.ITEM_COUNTED);

        var serialItem = inventoryStatusItemRepository.findFirstByInventoryStatusAndItemNumberAndSerialValue(inventoryStatus, "602152", "524625319197704").orElseThrow();
        var removedEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/" + serialItem.getId() + "/remove?reason=DISAPPEARED&comment=Gone", HttpMethod.DELETE, null, InventoryStatusItemCountChangeResponse.class);
        var removedResponse = removedEntity.getBody();
        assertThat(removedResponse).isNotNull();
        assertThat(removedResponse.getMessage()).isEqualTo("Changed status of item to DISAPPEARED");
        assertThat(removedResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(removedEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        var emptySerialItem = inventoryStatusItemRepository.findFirstByInventoryStatusAndItemNumberAndSerialValue(inventoryStatus, "602152", " ").orElseThrow();
        removedEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/" + emptySerialItem.getId() + "/remove?reason=DISAPPEARED&comment=Gone", HttpMethod.DELETE, null, InventoryStatusItemCountChangeResponse.class);
        removedResponse = removedEntity.getBody();
        assertThat(removedResponse).isNotNull();
        assertThat(removedResponse.getMessage()).isEqualTo("Changed status of item to DISAPPEARED");
        assertThat(removedResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(removedEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/194253408161?serialNumber=352721994559693", HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.ITEM_COUNTED);

        var updatedStockItemDetails = stockItemDetailRepository.getStockItemDetailsByValueIn(List.of("538886886086506", "985734169442046", "524625319197704"));
        assertThat(updatedStockItemDetails).isEmpty();

        // Check that we got one in unexpected
        inventoryStatusItemsEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/items?itemStatus=UNEXPECTED&page=0&size=10", GetInventoryStatusItemsResponse.class);
        assertThat(inventoryStatusItemsEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(inventoryStatusItemsEntity.getBody()).isNotNull();
        inventoryStatusItems = inventoryStatusItemsEntity.getBody();
        assertThat(inventoryStatusItems).isNotNull();
        assertThat(inventoryStatusItems.getTotalNumberOfItems()).isEqualTo(1);

        // Get inventory status items for inventory and check that phone is there
        inventoryStatusItemsEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/items?itemStatus=COUNTED&page=0&size=10", GetInventoryStatusItemsResponse.class);
        assertThat(inventoryStatusItemsEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(inventoryStatusItemsEntity.getBody()).isNotNull();
        inventoryStatusItems = inventoryStatusItemsEntity.getBody();
        assertThat(inventoryStatusItems).isNotNull();
        assertThat(inventoryStatusItems.getTotalNumberOfItems()).isEqualTo(4);
        phone = inventoryStatusItems.getInventoryStatuses().stream().filter(item -> item.getQuantity() == 1).findFirst().orElseThrow();
        assertThat(phone.getItemNumber()).isEqualTo("602152");
        assertThat(phone.getDescription()).isEqualTo("iPhone 14");
        assertThat(phone.getSerialType()).isEqualTo(ItemDetailType.IMEI);
        assertThat(phone.getSerialValue()).isEqualTo("524625319197704");
        assertThat(phone.getQuantity()).isEqualTo(1);
        assertThat(phone.getCountedQuantity()).isEqualTo(1);
        assertThat(phone.getCategory()).isEqualTo(InventoryItemCategory.TERMINALS);

        var adjustEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/602152?serialValue=3527294559693&status=SELLABLE&comment=Found", HttpMethod.POST, null, InventoryStatusItemCountChangeResponse.class);
        assertThat(adjustEntity.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        var adjustResponse = adjustEntity.getBody();
        assertThat(adjustResponse).isNotNull();
        assertThat(adjustResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(adjustResponse.getMessage()).isEqualTo("IMEI is not valid");

        adjustEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/602152?serialValue=352721994559693&status=SELLABLE&comment=Found", HttpMethod.POST, null, InventoryStatusItemCountChangeResponse.class);
        assertThat(adjustEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        adjustResponse = adjustEntity.getBody();
        assertThat(adjustResponse).isNotNull();
        assertThat(adjustResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(adjustResponse.getMessage()).isEqualTo("Item added to inventory status");

        // Check that we got one in adjusted now
        inventoryStatusItemsEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/items?itemStatus=ADJUSTED&page=0&size=10", GetInventoryStatusItemsResponse.class);
        assertThat(inventoryStatusItemsEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(inventoryStatusItemsEntity.getBody()).isNotNull();
        inventoryStatusItems = inventoryStatusItemsEntity.getBody();
        assertThat(inventoryStatusItems).isNotNull();
        assertThat(inventoryStatusItems.getTotalNumberOfItems()).isEqualTo(3);

        // And gone from UNEXPECTED
        inventoryStatusItemsEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/items?itemStatus=UNEXPECTED&page=0&size=10", GetInventoryStatusItemsResponse.class);
        assertThat(inventoryStatusItemsEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(inventoryStatusItemsEntity.getBody()).isNotNull();
        inventoryStatusItems = inventoryStatusItemsEntity.getBody();
        assertThat(inventoryStatusItems).isNotNull();
        assertThat(inventoryStatusItems.getTotalNumberOfItems()).isZero();

        var inventoryItem = inventoryStatusItemRepository.findFirstByInventoryStatusAndItemNumberAndSerialValue(inventoryStatus, "602152", "358513009612656").orElseThrow();

        adjustEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/" + inventoryItem.getId() + "/remove?reason=DISAPPEARED&comment=Gone", HttpMethod.DELETE, null, InventoryStatusItemCountChangeResponse.class);
        adjustResponse = adjustEntity.getBody();
        assertThat(adjustResponse).isNotNull();
        assertThat(adjustResponse.getMessage()).isEqualTo("Changed status of item to DISAPPEARED");
        assertThat(adjustResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(adjustEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        var requestEntity = new HttpEntity<>(CompleteInventoryStatusRequest.builder().notes("some test notes").build());
        var completeEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/complete", HttpMethod.PUT, requestEntity, InventoryStatusResponse.class);
        var completeResponse = completeEntity.getBody();
        assertThat(completeResponse).isNotNull();
        assertThat(completeResponse.getMessage()).isEqualTo("Inventory status completed");
        assertEquals(HttpStatus.OK, completeEntity.getStatusCode());
        assertThat(completeResponse.getResult()).isEqualTo(Result.SUCCESS);

        var inventory = inventoryStatusRepository.findById(inventoryStatus.getId()).orElseThrow();
        assertThat(inventory.getStatus()).isEqualTo(Status.COMPLETED);
        assertThat(inventory.getNotes()).isEqualTo("some test notes");

        updatedStockItemDetails = stockItemDetailRepository.getStockItemDetailsByValueIn(List.of("538886886086506", "985734169442046", "524625319197704"));
        assertThat(updatedStockItemDetails).hasSize(3);
        var removedDetail = updatedStockItemDetails.stream().filter(detail -> detail.getValue().equals("524625319197704")).findFirst().orElseThrow();
        assertThat(removedDetail.getStockItem().getRemoved()).isNotNull();
        assertThat(removedDetail.getStockItem().getStatus()).isEqualTo(StatusType.DISAPPEARED);

        final var stockItems = updatedStockItemDetails.stream().map(StockItemDetail::getStockItem).toList();
        assertThat(stockItems).hasSize(3);

        assertTrue(stockItems.stream().allMatch(item -> item.getStoreId() == 7878));
        assertTrue(stockItems.stream().allMatch(item -> item.getItemNumber().equals("602152")));
        assertTrue(stockItems.stream().allMatch(item -> StringUtils.isNotEmpty(item.getItemDetails().get(0).getValue())));

        var history = template.exchange("/v1/inventory-status?storeId=7878&page=0&size=10", HttpMethod.GET, null, ListInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, history.getStatusCode());
        ListInventoryStatusResponse body = history.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(body.getInventoryStatuses()).hasSize(1);
        var status = body.getInventoryStatuses().get(0);
        assertThat(status.getCostDifference()).isEqualByComparingTo(BigDecimal.valueOf(1298));
    }

    @Test
    @DisplayName("Remove an expected serialized item from status")
    void removeExpectedSerializedItem() throws IOException {
        mockGetStore(7878);
        mockFrontendNotification();
        mockIrisProductCatalogGet("602152");

        var itemDetail = ItemDetail.builder()
            .itemNumber("602152")
            .description("iPhone 14")
            .ean("194253408161")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("RA09")
            .productType("Terminals")
            .itemSerialType(ItemDetailType.IMEI)
            .build();
        itemDetailsRepository.save(itemDetail);

        var stockItem = stockItemService.createStockItem("602152", 7878, BigDecimal.valueOf(1234));
        stockItemService.createStockItemDetail(stockItem, SerialDetail.builder()
            .value("357385044266355")
            .type(ItemDetailType.IMEI)
            .build());
        stockItemService.saveStockItemEntity(stockItem);

        var responseEntity = template.exchange("/v1/inventory-status/7878?statusType=PARTIAL", HttpMethod.POST, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        ConfigureInventoryStatusResponse inventoryStatusResponse = responseEntity.getBody();
        assertThat(inventoryStatusResponse).isNotNull();
        var inventoryStatus = inventoryStatusResponse.getInventoryStatus();

        var addItemNumberResponse = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/item-number?itemNumber=602152", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertThat(addItemNumberResponse.getBody()).isNotNull();
        assertThat(addItemNumberResponse.getBody().getMessage()).isEqualTo("Item number added to inventory status");
        assertEquals(HttpStatus.OK, addItemNumberResponse.getStatusCode());
        assertThat(addItemNumberResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var createEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/create-partial", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        var createResponse = createEntity.getBody();
        assertThat(createResponse).isNotNull();
        assertThat(createResponse.getMessage()).isEqualTo("Creating partial inventory status");
        assertEquals(HttpStatus.OK, createEntity.getStatusCode());
        assertThat(createResponse).isNotNull();

        assertThat(createResponse.getResult()).isEqualTo(Result.SUCCESS);

        await()
            .until(() -> {
                var inventoryStatusEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId(), InventoryStatusSummary.class);
                assertEquals(HttpStatus.OK, inventoryStatusEntity.getStatusCode());
                var inventoryStatusSummary = inventoryStatusEntity.getBody();
                assertThat(inventoryStatusSummary).isNotNull();
                return inventoryStatusSummary.getStatus() == Status.CREATED;
            });

        // Begin the inventory status
        var beginEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/begin", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        var beginResponse = beginEntity.getBody();
        assertThat(beginResponse).isNotNull();
        assertThat(beginResponse.getMessage()).isEqualTo("Inventory status started");
        assertEquals(HttpStatus.OK, beginEntity.getStatusCode());
        assertThat(beginResponse).isNotNull();
        assertThat(beginResponse.getResult()).isEqualTo(Result.SUCCESS);

        // Get inventory status items for inventory and check that phone is there
        var inventoryStatusItemsEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/items?itemStatus=EXPECTED&page=0&size=10", GetInventoryStatusItemsResponse.class);
        assertThat(inventoryStatusItemsEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(inventoryStatusItemsEntity.getBody()).isNotNull();
        var inventoryStatusItems = inventoryStatusItemsEntity.getBody();
        assertThat(inventoryStatusItems).isNotNull();
        assertThat(inventoryStatusItems.getTotalNumberOfItems()).isEqualTo(1);
        var phone = inventoryStatusItems.getInventoryStatuses().get(0);
        assertThat(phone.getItemNumber()).isEqualTo("602152");
        assertThat(phone.getDescription()).isEqualTo("iPhone 14");
        assertThat(phone.getSerialType()).isEqualTo(ItemDetailType.IMEI);
        assertThat(phone.getSerialValue()).isEqualTo("357385044266355");
        assertThat(phone.getQuantity()).isEqualTo(1);
        assertThat(phone.getCountedQuantity()).isZero();
        assertThat(phone.getCategory()).isEqualTo(InventoryItemCategory.TERMINALS);

        // Mark the phone as stolen via the remove call
        var removeEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/" + phone.getId() + "/remove?reason=DISAPPEARED&comment=Gone&triggerNotifications=true", HttpMethod.DELETE, null, InventoryStatusItemCountChangeResponse.class);
        assertThat(removeEntity).isNotNull();
        assertThat(removeEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        var removeResponse = removeEntity.getBody();
        assertThat(removeResponse).isNotNull();
        assertThat(removeResponse.getResult()).isEqualTo(Result.SUCCESS);

        var requestEntity = new HttpEntity<>(CompleteInventoryStatusRequest.builder().notes("some test notes").build());
        var completeEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/complete", HttpMethod.PUT, requestEntity, InventoryStatusResponse.class);
        var completeResponse = completeEntity.getBody();
        assertThat(completeResponse).isNotNull();
        assertThat(completeResponse.getMessage()).isEqualTo("Inventory status completed");
        assertEquals(HttpStatus.OK, completeEntity.getStatusCode());
        assertThat(completeResponse.getResult()).isEqualTo(Result.SUCCESS);

        var inventory = inventoryStatusRepository.findById(inventoryStatus.getId()).orElseThrow();
        assertThat(inventory.getStatus()).isEqualTo(Status.COMPLETED);
        assertThat(inventory.getNotes()).isEqualTo("some test notes");

        var refreshedItem = stockItemRepository.findById(stockItem.getId()).orElseThrow();
        assertThat(refreshedItem.getRemoved()).isNotNull();
        assertThat(refreshedItem.getStatus()).isEqualTo(StatusType.DISAPPEARED);
        assertThat(refreshedItem.getItemEvents()).hasSize(1);

        var removedEvent = refreshedItem.getItemEvents().get(0);
        assertThat(removedEvent.getEvent()).isEqualTo(ItemEventType.INVENTORY_COUNT_ITEM_REMOVED);
        assertThat(removedEvent.getKey()).isEqualTo(ItemEventKeyType.INVENTORY_COUNT_ID);
        assertThat(removedEvent.getValue()).isEqualTo(inventoryStatus.getId().toString());
        assertThat(removedEvent.getSecondaryKey()).isEqualTo(ItemEventKeyType.COMMENT);
        assertThat(removedEvent.getSecondaryValue()).isEqualTo("Gone");
    }

    @Test
    @DisplayName("Scan item not part of partial status")
    void scanItemsNotPartOfPartialStatus() throws IOException {
        mockGetStore(7878);
        mockIrisProductCatalogGet("347789");
        mockFrontendNotification();

        var responseEntity = template.exchange("/v1/inventory-status/7878?statusType=PARTIAL", HttpMethod.POST, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        ConfigureInventoryStatusResponse inventoryStatusResponse = responseEntity.getBody();
        assertThat(inventoryStatusResponse).isNotNull();
        var inventoryStatus = inventoryStatusResponse.getInventoryStatus();

        mockIrisProductCatalogGetEan("6901443364381");
        var itemDetail = ItemDetail.builder()
            .itemNumber("347789")
            .description("Huawei E-3372")
            .ean("6901443364381")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("RB01")
            .itemSerialType(ItemDetailType.IMEI)
            .build();
        itemDetailsRepository.save(itemDetail);

        var stockItem = stockItemService.createStockItem("602152", 7878, BigDecimal.ONE);
        stockItemService.createStockItemDetail(stockItem, SerialDetail.builder()
            .value("357385044266355")
            .type(ItemDetailType.IMEI)
            .build());
        stockItemService.saveStockItemEntity(stockItem);

        var identifier = "357385044266355";
        var scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        var scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.UNEXPECTED_ITEM);
    }

    @Test
    @DisplayName("Complete a status")
    void completeStatus() throws IOException {
        mockGetStore(7878);
        mockFrontendNotification();

        var responseEntity = template.exchange("/v1/inventory-status/7878?statusType=PARTIAL", HttpMethod.POST, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        ConfigureInventoryStatusResponse inventoryStatusResponse = responseEntity.getBody();
        assertThat(inventoryStatusResponse).isNotNull();
        var inventoryStatus = inventoryStatusResponse.getInventoryStatus();

        var createEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/create-partial", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        var createResponse = createEntity.getBody();
        assertThat(createResponse).isNotNull();
        assertThat(createResponse.getMessage()).isEqualTo("Creating partial inventory status");
        assertEquals(HttpStatus.OK, createEntity.getStatusCode());
        assertThat(createResponse).isNotNull();

        assertThat(createResponse.getResult()).isEqualTo(Result.SUCCESS);

        await()
            .until(() -> {
                var inventoryStatusEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId(), InventoryStatusSummary.class);
                assertEquals(HttpStatus.OK, inventoryStatusEntity.getStatusCode());
                var inventoryStatusSummary = inventoryStatusEntity.getBody();
                assertThat(inventoryStatusSummary).isNotNull();
                return inventoryStatusSummary.getStatus() == Status.CREATED;
            });

        // Begin the inventory status
        var beginEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/begin", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        var beginResponse = beginEntity.getBody();
        assertThat(beginResponse).isNotNull();
        assertThat(beginResponse.getMessage()).isEqualTo("Inventory status started");
        assertEquals(HttpStatus.OK, beginEntity.getStatusCode());
        assertThat(beginResponse).isNotNull();
        assertThat(beginResponse.getResult()).isEqualTo(Result.SUCCESS);


        var requestEntity = new HttpEntity<>(CompleteInventoryStatusRequest.builder().notes("some test notes").build());
        var completeEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/complete", HttpMethod.PUT, requestEntity, InventoryStatusResponse.class);
        var completeResponse = completeEntity.getBody();
        assertThat(completeResponse).isNotNull();
        assertThat(completeResponse.getMessage()).isEqualTo("Inventory status completed");
        assertEquals(HttpStatus.OK, completeEntity.getStatusCode());
        assertThat(completeResponse.getResult()).isEqualTo(Result.SUCCESS);

        var inventory = inventoryStatusRepository.findById(inventoryStatus.getId()).orElseThrow();
        assertThat(inventory.getStatus()).isEqualTo(Status.COMPLETED);
        assertThat(inventory.getNotes()).isEqualTo("some test notes");
    }

    @Test
    @DisplayName("Scan items for inventory status")
    void scanItems() throws IOException {
        mockGetStore(7878);
        mockIrisProductCatalogGet("602152");
        mockIrisProductCatalogGet("347789");
        mockFrontendNotification();

        itemGroupRepository.save(ItemGroup.builder().itemGroup("RA09").description("Apple").build());
        itemGroupRepository.save(ItemGroup.builder().itemGroup("RB01").description("MBB Huawei").build());

        var responseEntity = template.exchange("/v1/inventory-status/7878?statusType=FULL", HttpMethod.POST, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        ConfigureInventoryStatusResponse inventoryStatusResponse = responseEntity.getBody();
        assertThat(inventoryStatusResponse).isNotNull();
        var inventoryStatus = inventoryStatusResponse.getInventoryStatus();

        await()
            .until(() -> {
                var inventoryStatusEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId(), InventoryStatusSummary.class);
                assertEquals(HttpStatus.OK, inventoryStatusEntity.getStatusCode());
                var inventoryStatusSummary = inventoryStatusEntity.getBody();
                assertThat(inventoryStatusSummary).isNotNull();
                return inventoryStatusSummary.getStatus() == Status.CREATED;
            });

        var identifier = "12345";
        var scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        var scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.UNKNOWN_ITEM);

        identifier = "0812451032383";
        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.UNKNOWN_EAN);

        identifier = "193575007915";
        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.UNKNOWN_ITEM);

        identifier = "194253749370";
        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.UNKNOWN_ITEM);

        mockIrisProductCatalogGetEan("194253408161");
        var itemDetail = ItemDetail.builder()
            .itemNumber("602152")
            .description("iPhone 14 128GB Midnat")
            .ean("194253408161")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("RA09")
            .itemSerialType(ItemDetailType.IMEI)
            .build();
        itemDetailsRepository.save(itemDetail);

        identifier = "194253408161";
        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.SCAN_IMEI_NO);

        mockIrisProductCatalogGetEan("6901443364381");
        itemDetail = ItemDetail.builder()
            .itemNumber("347789")
            .description("Huawei E-3372")
            .ean("6901443364381")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("RB01")
            .itemSerialType(ItemDetailType.SERIALNO)
            .build();
        itemDetailsRepository.save(itemDetail);

        identifier = "6901443364381";
        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.SCAN_SERIAL_NO);


        identifier = "357385044266355";
        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.UNKNOWN_IMEI);

        var stockItem = stockItemService.createStockItem("602152", 7878, BigDecimal.ONE);
        stockItemService.createStockItemDetail(stockItem, SerialDetail.builder()
            .value("357385044266355")
            .type(ItemDetailType.IMEI)
            .build());
        stockItemService.saveStockItemEntity(stockItem);

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.UNEXPECTED_ITEM);

        var unexpectedInventoryItem = inventoryStatusItemRepository.findByInventoryStatusAndItemNumber(inventoryStatus, "602152");
        assertThat(unexpectedInventoryItem).isPresent();
        assertThat(unexpectedInventoryItem.get().getCountedQuantity()).isEqualTo(1);
        assertThat(unexpectedInventoryItem.get().getQuantity()).isZero();
        assertThat(unexpectedInventoryItem.get().getItemNumber()).isEqualTo("602152");
        assertThat(unexpectedInventoryItem.get().getSerialType()).isEqualTo(ItemDetailType.IMEI);
        assertThat(unexpectedInventoryItem.get().getSerialValue()).isEqualTo("357385044266355");
        assertThat(unexpectedInventoryItem.get().getCategory()).isEqualTo(InventoryItemCategory.TERMINALS);

        var inventoryStatusEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId(), InventoryStatusSummary.class);
        assertEquals(HttpStatus.OK, inventoryStatusEntity.getStatusCode());
        var inventoryStatusSummary = inventoryStatusEntity.getBody();
        assertThat(inventoryStatusSummary).isNotNull();
        assertThat(inventoryStatusSummary.getTotalUnexpectedItems()).isEqualTo(1);

        inventoryStatusItemRepository.delete(unexpectedInventoryItem.get());

        InventoryStatusItem statusItem = InventoryStatusItem.builder()
            .itemNumber("602152")
            .serialType(ItemDetailType.IMEI)
            .serialValue("357385044266355")
            .countedQuantity(0)
            .adjustedQuantity(0)
            .quantity(1)
            .category(InventoryItemCategory.TERMINALS)
            .inventoryStatus(inventoryStatus)
            .build();
        inventoryStatusItemRepository.save(statusItem);

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.ITEM_COUNTED);

        var updatedItem = inventoryStatusItemRepository.findById(statusItem.getId()).orElseThrow();
        assertThat(updatedItem.getCountedQuantity()).isEqualTo(1);

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.ITEM_ALREADY_SCANNED);

        // delete inventory status again
        var deleteEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId(), HttpMethod.DELETE, null, InventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, deleteEntity.getStatusCode());
        var deleteResponse = deleteEntity.getBody();
        assertThat(deleteResponse).isNotNull();
        assertThat(deleteResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(deleteResponse.getMessage()).isEqualTo("Inventory status deleted");
    }

    @Test
    @DisplayName("Scan and change non serialized items")
    void scanNonSerializedItems() throws IOException {
        mockGetStore(7878);
        mockIrisProductCatalogGet("600948");
        mockIrisProductCatalogGetEan("8806090839344");
        mockFrontendNotification();

        itemGroupRepository.save(ItemGroup.builder().itemGroup("AJ01").description("Covers").build());

        var responseEntity = template.exchange("/v1/inventory-status/7878?statusType=FULL", HttpMethod.POST, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        ConfigureInventoryStatusResponse inventoryStatusResponse = responseEntity.getBody();
        assertThat(inventoryStatusResponse).isNotNull();
        var inventoryStatus = inventoryStatusResponse.getInventoryStatus();

        var itemDetail = ItemDetail.builder()
            .itemNumber("600948")
            .description("Samsung cover")
            .ean("8806090839344")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("AJ01")
            .costPrice(BigDecimal.ONE)
            .itemSerialType(ItemDetailType.NONE)
            .build();
        itemDetailsRepository.save(itemDetail);

        var stockItem = stockItemService.createStockItem("600948", 7878, BigDecimal.ONE);
        stockItemService.saveStockItemEntity(stockItem);

        InventoryStatusItem statusItem = InventoryStatusItem.builder()
            .itemNumber("600948")
            .serialType(ItemDetailType.NONE)
            .countedQuantity(0)
            .adjustedQuantity(0)
            .quantity(1)
            .category(InventoryItemCategory.ACCESSORIES)
            .inventoryStatus(inventoryStatus)
            .build();
        inventoryStatusItemRepository.save(statusItem);

        var identifier = "8806090839344";
        var scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        var scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.ITEM_COUNTED);

        var updatedItem = inventoryStatusItemRepository.findById(statusItem.getId()).orElseThrow();
        assertThat(updatedItem.getCountedQuantity()).isEqualTo(1);

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.EXPECTED_QUANTITY_EXCEEDED);

        assertThat(scanResponse.getItemDetails().getQuantity()).isEqualTo(1);
        assertThat(scanResponse.getItemDetails().getCountedQuantity()).isEqualTo(2);

        updatedItem = inventoryStatusItemRepository.findById(statusItem.getId()).orElseThrow();
        assertThat(updatedItem.getCountedQuantity()).isEqualTo(2);

        var resetEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/600948", HttpMethod.DELETE, null, InventoryStatusItemCountChangeResponse.class);
        assertEquals(HttpStatus.OK, resetEntity.getStatusCode());
        var resetResponse = resetEntity.getBody();
        assertThat(resetResponse).isNotNull();
        assertThat(resetResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(resetResponse.getMessage()).isEqualTo("Counted quantity reset to 0");
        assertThat(resetResponse.getItemDetails()).isNotNull();
        assertThat(resetResponse.getItemDetails().getItemNumber()).isEqualTo("600948");
        assertThat(resetResponse.getItemDetails().getCountedQuantity()).isZero();

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/" + identifier, HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());

        var undoEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/600948", HttpMethod.PATCH, null, InventoryStatusItemCountChangeResponse.class);
        assertEquals(HttpStatus.OK, undoEntity.getStatusCode());
        var undoResponse = undoEntity.getBody();
        assertThat(undoResponse).isNotNull();
        assertThat(undoResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(undoResponse.getMessage()).isEqualTo("Counted quantity changed to 0");

        undoEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/600948", HttpMethod.PATCH, null, InventoryStatusItemCountChangeResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, undoEntity.getStatusCode());
        undoResponse = undoEntity.getBody();
        assertThat(undoResponse).isNotNull();
        assertThat(undoResponse.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(undoResponse.getMessage()).isEqualTo("Counted quantity is already 0");

        resetEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/600948?quantity=3&status=SELLABLE&comment=test kommentar", HttpMethod.PUT, null, InventoryStatusItemCountChangeResponse.class);
        assertEquals(HttpStatus.OK, resetEntity.getStatusCode());
        resetResponse = resetEntity.getBody();
        assertThat(resetResponse).isNotNull();
        assertThat(resetResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(resetResponse.getMessage()).isEqualTo("Counted quantity confirmed to 3");

        var deleteEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId(), HttpMethod.DELETE, null, InventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, deleteEntity.getStatusCode());
        var deleteResponse = deleteEntity.getBody();
        assertThat(deleteResponse).isNotNull();
        assertThat(deleteResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(deleteResponse.getMessage()).isEqualTo("Inventory status deleted");
    }

    @DisplayName("Create a new FULL stock inventory status")
    @Test
    void createNewFullInventoryStatus() throws IOException {
        mockGetStore(7878);
        mockFrontendNotification();

        var itemGroup = ItemGroup.builder().itemGroup("RA09").description("iPhones").build();
        itemGroupRepository.save(itemGroup);

        var itemGroup2 = ItemGroup.builder().itemGroup("AJ04").description("Covers").build();
        itemGroupRepository.save(itemGroup2);

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("602152")
            .description("iPhone 14")
            .ean("194253408161")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("RA09")
            .productType("Terminals")
            .itemSerialType(ItemDetailType.IMEI)
            .build());

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("102152")
            .description("iPhone 14 Cover")
            .ean("194253408162")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("AJ04")
            .productType("Covers")
            .itemSerialType(ItemDetailType.NONE)
            .build());


        var stockItem = stockItemService.createStockItem("602152", 7878, BigDecimal.valueOf(1234));
        stockItemService.createStockItemDetail(stockItem, SerialDetail.builder()
            .value(" ")
            .type(ItemDetailType.IMEI)
            .build());
        stockItemService.saveStockItemEntity(stockItem);

        stockItem = stockItemService.createStockItem("602152", 7878, BigDecimal.valueOf(1234));
        stockItemService.createStockItemDetail(stockItem, SerialDetail.builder()
            .value(" ")
            .type(ItemDetailType.IMEI)
            .build());
        stockItemService.saveStockItemEntity(stockItem);

        stockItemService.saveStockItemEntity(stockItemService.createStockItem("102152", 7878, BigDecimal.valueOf(134)));
        stockItemService.saveStockItemEntity(stockItemService.createStockItem("102152", 7878, BigDecimal.valueOf(134)));
        stockItemService.saveStockItemEntity(stockItemService.createStockItem("102152", 7878, BigDecimal.valueOf(134)));
        stockItemService.saveStockItemEntity(stockItemService.createStockItem("102152", 7878, BigDecimal.valueOf(134)));

        var responseEntity = template.exchange("/v1/inventory-status/7878?statusType=FULL", HttpMethod.POST, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        var response = responseEntity.getBody();
        assertThat(response).isNotNull();

        assertThat(response.getMessage()).isEqualTo("Inventory status created");
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);

        assertThat(response.getInventoryStatus()).isNotNull();

        var inventoryStatus = response.getInventoryStatus();
        assertThat(inventoryStatus.getStoreId()).isEqualTo(7878);
        assertThat(inventoryStatus.getStatusType()).isEqualTo(InventoryStatusType.FULL);
        assertThat(inventoryStatus.getId()).isNotNull();
        assertThat(inventoryStatus.getCreatedAt()).isNotNull();
        assertThat(inventoryStatus.getCreatedBy()).isEqualTo("system");

        assertThat(inventoryStatus.getItemGroups()).isNull();

        assertThat(response.getItemGroups()).hasSize(2);

        var expectedItems = List.of(
            new ItemGroupSummary("RA09", "iPhones", 2),
            new ItemGroupSummary("AJ04", "Covers", 4)
        );

        assertThat(response.getItemGroups()).hasSameElementsAs(expectedItems);

        assertThat(response.getScannerUsers()).isEmpty();

        await()
            .until(() -> {
                var inventoryStatusEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId(), InventoryStatusSummary.class);
                assertEquals(HttpStatus.OK, inventoryStatusEntity.getStatusCode());
                var inventoryStatusSummary = inventoryStatusEntity.getBody();
                assertThat(inventoryStatusSummary).isNotNull();
                return inventoryStatusSummary.getStatus() == Status.CREATED;
            });

        mockFrontendNotification();

        var items = inventoryStatusItemRepository.findAll();
        assertThat(items).hasSize(3);

        var iphoneItem = items.stream().filter(item -> item.getItemNumber().equals("602152"))
            .findFirst().orElseThrow();
        assertThat(iphoneItem.getSerialValue()).isEqualTo(" ");
        assertThat(iphoneItem.getSerialType()).isEqualTo(ItemDetailType.IMEI);
        assertThat(iphoneItem.getQuantity()).isEqualTo(1);

        assertThat(items.stream().filter(item -> item.getItemNumber().equals("102152"))
            .findFirst().orElseThrow().getQuantity()).isEqualTo(4);

        var joinEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/join", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, joinEntity.getStatusCode());
        var joinResponse = joinEntity.getBody();
        assertThat(joinResponse).isNotNull();
        assertThat(joinResponse.getMessage()).isEqualTo("Username system joined inventory status");
        assertThat(joinResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(joinResponse.getScannerUsers()).hasSize(1);
        assertThat(joinResponse.getScannerUsers().get(0)).isEqualTo("system");

        var history = template.exchange("/v1/inventory-status?storeId=7878&page=0&size=10", HttpMethod.GET, null, ListInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, history.getStatusCode());
        ListInventoryStatusResponse body = history.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(body.getInventoryStatuses()).hasSizeGreaterThanOrEqualTo(1);
        assertThat(body.getTotalNumberOfItems()).isPositive();

        var historyItem = body.getInventoryStatuses().get(0);
        assertThat(historyItem.getStoreId()).isEqualTo(7878);
        assertThat(historyItem.getStatusType()).isEqualTo(InventoryStatusType.FULL);
        assertThat(historyItem.getStatus()).isEqualTo(Status.CREATED);
        assertThat(historyItem.getId()).isNotNull();
        assertThat(historyItem.getCreatedAt()).isNotNull();
        assertThat(historyItem.getCreatedBy()).isEqualTo("system");
        assertThat(historyItem.getCountedItems()).isZero();
        assertThat(historyItem.getCostDifference()).isEqualTo(BigDecimal.ZERO);

        var getResponse = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId(), HttpMethod.GET, null, InventoryStatusSummary.class);
        assertEquals(HttpStatus.OK, getResponse.getStatusCode());
        var getResponseBody = getResponse.getBody();
        assertThat(getResponseBody).isNotNull();
        assertThat(getResponseBody.getStoreId()).isEqualTo(7878);
        assertThat(getResponseBody.getStoreName()).isEqualTo("YouSee Roskilde");
        assertThat(getResponseBody.getStatusType()).isEqualTo(InventoryStatusType.FULL);
        assertThat(getResponseBody.getStatus()).isEqualTo(Status.CREATED);
        assertThat(getResponseBody.getId()).isNotNull();
        assertThat(getResponseBody.getCreatedAt()).isNotNull();
        assertThat(getResponseBody.getCreatedBy()).isEqualTo("system");
        assertThat(getResponseBody.getScannerUsers()).contains("system");
        assertThat(getResponseBody.getCountStatus()).containsKey(InventoryItemCategory.TERMINALS);
        assertThat(getResponseBody.getCountStatus()).containsKey(InventoryItemCategory.ACCESSORIES);

        var beginResponse = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/begin", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, beginResponse.getStatusCode());
        var beginResponseBody = beginResponse.getBody();
        assertThat(beginResponseBody).isNotNull();
        assertThat(beginResponseBody.getMessage()).isEqualTo("Inventory status started");
        assertThat(beginResponseBody.getResult()).isEqualTo(Result.SUCCESS);

        beginResponse = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/begin", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        beginResponseBody = beginResponse.getBody();
        assertThat(beginResponseBody).isNotNull();
        assertThat(beginResponseBody.getMessage()).isEqualTo("Inventory status is not in CREATED status");
        assertEquals(HttpStatus.BAD_REQUEST, beginResponse.getStatusCode());
        assertThat(beginResponseBody.getResult()).isEqualTo(Result.INPUT_ERROR);
    }

    @DisplayName("Create a new PARTIAL stock inventory status")
    @Test
    void createNewPartialInventoryStatus() {

        var responseEntity = template.exchange("/v1/inventory-status/7878?statusType=PARTIAL", HttpMethod.POST, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertThat(response).isNotNull();

        assertThat(response.getMessage()).isEqualTo("Inventory status created");
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);

        assertThat(response.getInventoryStatus()).isNotNull();

        var inventoryStatus = response.getInventoryStatus();
        assertThat(inventoryStatus.getStoreId()).isEqualTo(7878);
        assertThat(inventoryStatus.getStatusType()).isEqualTo(InventoryStatusType.PARTIAL);
        assertThat(inventoryStatus.getStatus()).isEqualTo(Status.CREATING);
        assertThat(inventoryStatus.getId()).isNotNull();
        assertThat(inventoryStatus.getCreatedAt()).isNotNull();
        assertThat(inventoryStatus.getCreatedBy()).isEqualTo("system");

        var itemGroup = ItemGroup.builder().itemGroup("AJ02").description("Test group 2").build();
        itemGroupRepository.save(itemGroup);

        var addItemGroupResponse = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/item-group?itemGroup=AJ02", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertThat(addItemGroupResponse.getBody()).isNotNull();
        assertThat(addItemGroupResponse.getBody().getMessage()).isEqualTo("Item group added to inventory status");
        assertEquals(HttpStatus.OK, addItemGroupResponse.getStatusCode());
        assertThat(addItemGroupResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var updatedInventoryStatus = addItemGroupResponse.getBody().getInventoryStatus();
        assertThat(updatedInventoryStatus.getItemGroups()).isNull();

        assertThat(addItemGroupResponse.getBody().getItemGroups()).hasSize(1);

        var expectedItems = List.of(
            new ItemGroupSummary("AJ02", "Test group 2", 0)
        );

        assertThat(addItemGroupResponse.getBody().getItemGroups()).hasSameElementsAs(expectedItems);

        var deleteItemGroupResponse = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/item-group?itemGroup=AJ02", HttpMethod.DELETE, null, ConfigureInventoryStatusResponse.class);
        assertThat(deleteItemGroupResponse.getBody()).isNotNull();
        assertThat(deleteItemGroupResponse.getBody().getMessage()).isEqualTo("Item group removed from inventory status");
        assertEquals(HttpStatus.OK, deleteItemGroupResponse.getStatusCode());
        assertThat(deleteItemGroupResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        updatedInventoryStatus = deleteItemGroupResponse.getBody().getInventoryStatus();
        assertThat(updatedInventoryStatus.getItemGroups()).isNull();

        assertThat(deleteItemGroupResponse.getBody().getItemGroups()).isEmpty();

        var itemDetail = ItemDetail.builder()
            .itemNumber("602182")
            .description("Test item")
            .ean("12345")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("AJ02")
            .build();
        itemDetailsRepository.save(itemDetail);

        var addItemNumberResponse = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/item-number?itemNumber=602182", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertThat(addItemNumberResponse.getBody()).isNotNull();
        assertThat(addItemNumberResponse.getBody().getMessage()).isEqualTo("Item number added to inventory status");
        assertEquals(HttpStatus.OK, addItemNumberResponse.getStatusCode());
        assertThat(addItemNumberResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        updatedInventoryStatus = addItemNumberResponse.getBody().getInventoryStatus();
        assertThat(updatedInventoryStatus.getItemNumbers()).isNull();

        assertThat(addItemNumberResponse.getBody().getItemNumbers()).hasSize(1);
        var expectedItemsItems = List.of(
            new ItemNumberSummary("602182", "Test item", "12345", "Test group 2", AssortmentStatus.ASSORTMENT, 0)
        );

        assertThat(addItemNumberResponse.getBody().getItemNumbers()).hasSameElementsAs(expectedItemsItems);

        var deleteItemNumberResponse = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/item-number?itemNumber=602182", HttpMethod.DELETE, null, ConfigureInventoryStatusResponse.class);
        assertThat(deleteItemNumberResponse.getBody()).isNotNull();
        assertThat(deleteItemNumberResponse.getBody().getMessage()).isEqualTo("Item number removed from inventory status");
        assertEquals(HttpStatus.OK, deleteItemNumberResponse.getStatusCode());
        assertThat(deleteItemNumberResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        updatedInventoryStatus = deleteItemNumberResponse.getBody().getInventoryStatus();
        assertThat(updatedInventoryStatus.getItemNumbers()).isNull();
        assertThat(deleteItemNumberResponse.getBody().getItemNumbers()).isEmpty();
    }

    @DisplayName("Create a new PARTIAL stock inventory status for item just changed to SERIALNO")
    @Test
    void createNewPartialInventoryStatusForItemJustChangedToSerialNo() throws IOException {

        mockGetStore(7878);
        mockFrontendNotification();
        mockIrisProductCatalogGetEan("194253408161");
        mockIrisProductCatalogGet("602152");

        var itemGroup = ItemGroup.builder().itemGroup("AJ02").description("Test group 2").build();
        itemGroupRepository.save(itemGroup);

        stockItemService.saveStockItemEntity(stockItemService.createStockItem("602152", 7878, BigDecimal.valueOf(1234)));
        stockItemService.saveStockItemEntity(stockItemService.createStockItem("602152", 7878, BigDecimal.valueOf(1234)));

        StockItem stockItem = stockItemService.createStockItem("602152", 7878, BigDecimal.valueOf(1234));
        stockItemService.createStockItemDetail(stockItem, SerialDetail.builder()
            .value("SERIAL3")
            .type(ItemDetailType.SERIALNO)
            .build());
        stockItemService.saveStockItemEntity(stockItem);

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("602152")
            .description("Test item")
            .ean("12345")
            .itemSerialType(ItemDetailType.SERIALNO)
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .itemGroup("AJ02")
            .costPrice(BigDecimal.TEN)
            .build());

        var responseEntity = template.exchange("/v1/inventory-status/7878?statusType=PARTIAL", HttpMethod.POST, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertThat(response).isNotNull();

        assertThat(response.getMessage()).isEqualTo("Inventory status created");
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);

        assertThat(response.getInventoryStatus()).isNotNull();

        var inventoryStatus = response.getInventoryStatus();

        var addItemNumberResponse = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/item-number?itemNumber=602152", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertThat(addItemNumberResponse.getBody()).isNotNull();
        assertThat(addItemNumberResponse.getBody().getMessage()).isEqualTo("Item number added to inventory status");
        assertEquals(HttpStatus.OK, addItemNumberResponse.getStatusCode());
        assertThat(addItemNumberResponse.getBody().getResult()).isEqualTo(Result.SUCCESS);

        var createEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/create-partial", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        var createResponse = createEntity.getBody();
        assertThat(createResponse).isNotNull();
        assertThat(createResponse.getMessage()).isEqualTo("Creating partial inventory status");
        assertEquals(HttpStatus.OK, createEntity.getStatusCode());
        assertThat(createResponse).isNotNull();

        assertThat(createResponse.getResult()).isEqualTo(Result.SUCCESS);

        await()
            .until(() -> {
                var inventoryStatusEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId(), InventoryStatusSummary.class);
                assertEquals(HttpStatus.OK, inventoryStatusEntity.getStatusCode());
                var inventoryStatusSummary = inventoryStatusEntity.getBody();
                assertThat(inventoryStatusSummary).isNotNull();
                return inventoryStatusSummary.getStatus() == Status.CREATED;
            });

        // Begin the inventory status
        var beginEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/begin", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        var beginResponse = beginEntity.getBody();
        assertThat(beginResponse).isNotNull();
        assertThat(beginResponse.getMessage()).isEqualTo("Inventory status started");
        assertEquals(HttpStatus.OK, beginEntity.getStatusCode());
        assertThat(beginResponse).isNotNull();
        assertThat(beginResponse.getResult()).isEqualTo(Result.SUCCESS);

        // Get inventory status items for inventory and check that phone is there
        var inventoryStatusItemsEntity = template.getForEntity("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/items?itemStatus=EXPECTED&page=0&size=10", GetInventoryStatusItemsResponse.class);
        assertThat(inventoryStatusItemsEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(inventoryStatusItemsEntity.getBody()).isNotNull();
        var inventoryStatusItems = inventoryStatusItemsEntity.getBody();
        assertThat(inventoryStatusItems).isNotNull();
        assertThat(inventoryStatusItems.getTotalNumberOfItems()).isEqualTo(3);
        var phone = inventoryStatusItems.getInventoryStatuses().get(1);
        assertThat(phone.getItemNumber()).isEqualTo("602152");
        assertThat(phone.getDescription()).isEqualTo("Test item");
        assertThat(phone.getSerialType()).isEqualTo(ItemDetailType.SERIALNO);
        assertThat(phone.getSerialValue()).isEqualTo(" ");
        assertThat(phone.getQuantity()).isEqualTo(1);
        assertThat(phone.getCountedQuantity()).isZero();

        var scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/194253408161?serialNumber=SERIAL1", HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        var scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.ITEM_COUNTED);

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/194253408161?serialNumber=SERIAL2", HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.ITEM_COUNTED);

        scanEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/scan/SERIAL3", HttpMethod.PUT, null, InventoryScanResponse.class);
        assertEquals(HttpStatus.OK, scanEntity.getStatusCode());
        scanResponse = scanEntity.getBody();
        assertThat(scanResponse).isNotNull();
        assertThat(scanResponse.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(scanResponse.getScanResult()).isEqualTo(StatusScanResult.ITEM_COUNTED);

        var requestEntity = new HttpEntity<>(CompleteInventoryStatusRequest.builder().notes("some test notes").build());
        var completeEntity = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/complete", HttpMethod.PUT, requestEntity, InventoryStatusResponse.class);
        var completeResponse = completeEntity.getBody();
        assertThat(completeResponse).isNotNull();
        assertThat(completeResponse.getMessage()).isEqualTo("Inventory status completed");
        assertEquals(HttpStatus.OK, completeEntity.getStatusCode());
        assertThat(completeResponse.getResult()).isEqualTo(Result.SUCCESS);

        var stockItem1 = stockItemService.findStockItemByDetails(7878, "602152", "SERIAL1");
        assertThat(stockItem1).isNotNull();
        assertThat(stockItem1.getItemDetails()).hasSize(1);
        assertThat(stockItem1.getItemDetails().get(0).getValue()).isEqualTo("SERIAL1");
        assertThat(stockItem1.getItemDetails().get(0).getDetail()).isEqualTo(ItemDetailType.SERIALNO);

        var stockItem2 = stockItemService.findStockItemByDetails(7878, "602152", "SERIAL2");
        assertThat(stockItem2).isNotNull();
        assertThat(stockItem2.getItemDetails()).hasSize(1);
        assertThat(stockItem2.getItemDetails().get(0).getValue()).isEqualTo("SERIAL2");
        assertThat(stockItem2.getItemDetails().get(0).getDetail()).isEqualTo(ItemDetailType.SERIALNO);

        var stockItem3 = stockItemService.findStockItemByDetails(7878, "602152", "SERIAL3");
        assertThat(stockItem3).isNotNull();
        assertThat(stockItem3.getItemDetails()).hasSize(1);
        assertThat(stockItem3.getItemDetails().get(0).getValue()).isEqualTo("SERIAL3");
        assertThat(stockItem3.getItemDetails().get(0).getDetail()).isEqualTo(ItemDetailType.SERIALNO);
    }

    @DisplayName("Test input validation adding item group to inventory status")
    @Test
    void addAndRemoveItemGroupToPartialStatus() {

        var createStatusEntity = template.exchange("/v1/inventory-status/7878?statusType=FULL", HttpMethod.POST, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, createStatusEntity.getStatusCode());

        var inventoryStatusResponse = createStatusEntity.getBody();
        assertThat(inventoryStatusResponse).isNotNull();

        var addToUnknownResponse = template.exchange("/v1/inventory-status/7878/123/item-group?itemGroup=AJ01", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, addToUnknownResponse.getStatusCode());
        assertThat(addToUnknownResponse.getBody()).isNotNull();
        assertThat(addToUnknownResponse.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(addToUnknownResponse.getBody().getMessage()).isEqualTo("Inventory status with id 123 not found");

        var inventoryStatus = createStatusEntity.getBody().getInventoryStatus();
        var addToWrongStoreResponse = template.exchange("/v1/inventory-status/7879/" + inventoryStatus.getId() + "/item-group?itemGroup=AJ01", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, addToWrongStoreResponse.getStatusCode());
        assertThat(addToWrongStoreResponse.getBody()).isNotNull();
        assertThat(addToWrongStoreResponse.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(addToWrongStoreResponse.getBody().getMessage()).isEqualTo("Inventory status with id " + inventoryStatus.getId() + " does not match storeId 7879");

        var addWithUnknownGroupResponse = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/item-group?itemGroup=AJ01", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, addWithUnknownGroupResponse.getStatusCode());
        assertThat(addWithUnknownGroupResponse.getBody()).isNotNull();
        assertThat(addWithUnknownGroupResponse.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(addWithUnknownGroupResponse.getBody().getMessage()).isEqualTo("Item group AJ01 does not exist");

        var itemGroup = ItemGroup.builder().itemGroup("AJ01").description("Test group").build();
        itemGroupRepository.save(itemGroup);

        var addToWrongTypeResponse = template.exchange("/v1/inventory-status/7878/" + inventoryStatus.getId() + "/item-group?itemGroup=AJ01", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, addToWrongTypeResponse.getStatusCode());
        assertThat(addToWrongTypeResponse.getBody()).isNotNull();
        assertThat(addToWrongTypeResponse.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(addToWrongTypeResponse.getBody().getMessage()).isEqualTo("Items and item groups cannot be added to FULL inventory status");
    }

    @DisplayName("Test input validation adding item number to inventory status")
    @Test
    void addAndRemoveItemNumberToPartialStatus() {

        var createStatusEntity = template.exchange("/v1/inventory-status/7876?statusType=FULL", HttpMethod.POST, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.OK, createStatusEntity.getStatusCode());

        var inventoryStatusResponse = createStatusEntity.getBody();
        assertThat(inventoryStatusResponse).isNotNull();

        var addToUnknownResponse = template.exchange("/v1/inventory-status/7876/123/item-number?itemNumber=601575", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, addToUnknownResponse.getStatusCode());
        assertThat(addToUnknownResponse.getBody()).isNotNull();
        assertThat(addToUnknownResponse.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(addToUnknownResponse.getBody().getMessage()).isEqualTo("Inventory status with id 123 not found");

        var inventoryStatus = createStatusEntity.getBody().getInventoryStatus();
        var addToWrongStoreResponse = template.exchange("/v1/inventory-status/7879/" + inventoryStatus.getId() + "/item-number?itemNumber=601575", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, addToWrongStoreResponse.getStatusCode());
        assertThat(addToWrongStoreResponse.getBody()).isNotNull();
        assertThat(addToWrongStoreResponse.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(addToWrongStoreResponse.getBody().getMessage()).isEqualTo("Inventory status with id " + inventoryStatus.getId() + " does not match storeId 7879");

        var addWithUnknownGroupResponse = template.exchange("/v1/inventory-status/7876/" + inventoryStatus.getId() + "/item-number?itemNumber=601575", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, addWithUnknownGroupResponse.getStatusCode());
        assertThat(addWithUnknownGroupResponse.getBody()).isNotNull();
        assertThat(addWithUnknownGroupResponse.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(addWithUnknownGroupResponse.getBody().getMessage()).isEqualTo("Item number 601575 does not exist");

        var itemGroup = ItemDetail.builder().itemNumber("601575").description("Test item").build();
        itemDetailsRepository.save(itemGroup);

        var addToWrongTypeResponse = template.exchange("/v1/inventory-status/7876/" + inventoryStatus.getId() + "/item-number?itemNumber=601575", HttpMethod.PUT, null, ConfigureInventoryStatusResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, addToWrongTypeResponse.getStatusCode());
        assertThat(addToWrongTypeResponse.getBody()).isNotNull();
        assertThat(addToWrongTypeResponse.getBody().getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(addToWrongTypeResponse.getBody().getMessage()).isEqualTo("Items and item groups cannot be added to FULL inventory status");

    }

    @DisplayName("Test call to get inventory history")
    @Test
    void getInventoryHistory() {

        var response = template.exchange("/v1/inventory-status?storeId=7879&page=0&size=10&status=CREATING", HttpMethod.GET, null, ListInventoryStatusResponse.class);
        ListInventoryStatusResponse body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(body.getMessage()).isEqualTo("Returning inventory status");
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertThat(body.getInventoryStatuses()).isEmpty();
        assertThat(body.getTotalNumberOfItems()).isZero();
    }

    protected void mockFrontendNotification() {
        stubFor(post(urlEqualTo("/mockFrontendNotifierService/send-to-store"))
            .withRequestBody(containing("payload"))
            .withRequestBody(containing("update:"))
            .withRequestBody(containing("storeId"))
            .withRequestBody(containing("type"))
            .withRequestBody(containing("inventoryStatus"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("OK")));
    }

    private void mockIrisProductCatalogGetEan(final String ean) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/item-catalog/ean/" + ean))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/product-catalog-" + ean + ".json"))));
    }

    private void mockIrisProductCatalogGet(final String itemNumber) throws IOException {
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

    private String getResponse(final String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)));
    }
}
