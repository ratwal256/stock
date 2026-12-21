package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.events.accounting.CostCenterType;
import dk.nuuday.smrbo.platform.rest.security.AuthenticationService;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.EanOverride;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.ItemGroup;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.Inventory;
import dk.nuuday.smrbo.stock.model.item.ItemChangeValueOverviewResponse;
import dk.nuuday.smrbo.stock.model.item.ItemChangeValueRequest;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemDetails;
import dk.nuuday.smrbo.stock.model.item.ItemDetailsResponse;
import dk.nuuday.smrbo.stock.model.item.ItemDetailsUpdateRequest;
import dk.nuuday.smrbo.stock.model.item.ItemGroupsResponse;
import dk.nuuday.smrbo.stock.model.item.ItemInventoryResponse;
import dk.nuuday.smrbo.stock.model.item.ItemReturnToType;
import dk.nuuday.smrbo.stock.model.item.StoreItemsEnRouteResponse;
import dk.nuuday.smrbo.stock.model.item.StoreItemsInStockResponse;
import dk.nuuday.smrbo.stock.model.item.UnitDetailsResponse;
import dk.nuuday.smrbo.stock.model.replenisment.ItemGroupStoreUsageCategoryResponse;
import dk.nuuday.smrbo.stock.model.replenisment.StoreUsageCategoryUpdate;
import dk.nuuday.smrbo.stock.model.replenisment.UpdateItemGroupStoreUsageCategory;
import dk.nuuday.smrbo.stock.model.replenisment.UsageCategory;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.repositories.EanOverrideRepository;
import dk.nuuday.smrbo.stock.repositories.ItemDetailHistoryRepository;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.ItemGroupRepository;
import dk.nuuday.smrbo.stock.repositories.ItemGroupStoreUsageCategoryRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemDetailRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.StoreItemValueService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@AutoConfigureObservability
@EnableTestcontainers
class ItemControllerTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private StockItemDetailRepository stockItemDetailRepository;
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;
    @Autowired
    private ItemGroupRepository itemGroupRepository;
    @Autowired
    private StockItemRepository stockItemRepository;
    @Autowired
    private ItemGroupStoreUsageCategoryRepository itemGroupStoreUsageCategoryRepository;
    @Autowired
    private StoreItemValueService storeItemValueService;
    @Autowired
    private ItemDetailHistoryRepository itemDetailHistoryRepository;
    @Autowired
    private EanOverrideRepository eanOverrideRepository;
    @SpyBean
    private AuthenticationService authenticationService;

    @AfterEach
    public void cleanup() {
        itemDetailHistoryRepository.deleteAll();
        itemGroupStoreUsageCategoryRepository.deleteAll();
        itemDetailsRepository.deleteAll();
        itemGroupRepository.deleteAll();
        stockItemDetailRepository.deleteAll();
        stockItemRepository.deleteAll();
        eanOverrideRepository.deleteAll();
    }

    @Test
    @DisplayName("Test that we can get the change value overview information")
    void getItemChangeValueOverview() throws IOException, InternalErrorException {

        mockGetStores();
        String itemNumber = "602152";
        Integer storeId = 7800;
        mockIrisProductCatalogGet(itemNumber);
        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("602152")
            .description("iPhone 14 128GB Midnat")
            .costPrice(BigDecimal.valueOf(5995))
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .build());

        var stockItem = StockItem.builder()
            .itemNumber(itemNumber)
            .added(LocalDateTime.now())
            .currentValue(BigDecimal.valueOf(1000))
            .storeId(storeId)
            .status(StatusType.SELLABLE)
            .location(LocationType.IN_STORE)
            .costPrice(BigDecimal.valueOf(1000))
            .build();

        var stockItemDetail = StockItemDetail.builder()
            .stockItem(stockItem)
            .detail(ItemDetailType.IMEI)
            .value("863739004906094")
            .build();

        stockItemDetailRepository.save(stockItemDetail);
        stockItemRepository.save(stockItem);
        storeItemValueService.updateStoreItemValue(itemNumber, storeId);

        var responseEntity = template.getForEntity("/v1/item/" + itemNumber + "/change-value", ItemChangeValueOverviewResponse.class);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).isNotNull();
        var body = responseEntity.getBody();
        assertThat(body.getResult()).isEqualTo(Result.SUCCESS);
        var overview = body.getOverview();
        assertThat(overview.getCostPrice().setScale(1, RoundingMode.HALF_UP)).isEqualTo(BigDecimal.valueOf(5995.0));
        assertThat(overview.getItemNumber()).isEqualTo(itemNumber);
        assertThat(overview.getDescription()).isEqualTo("iPhone 14 128GB Midnat");
        assertThat(overview.getAssortmentStatus()).isEqualTo(AssortmentStatus.ASSORTMENT);
        assertThat(overview.getStores()).hasSize(1);

        var store = overview.getStores().get(0);
        assertThat(store.getStoreId()).isEqualTo(7800);
        assertThat(store.getStoreName()).isEqualTo("IRMA Shadow");
        assertThat(store.getCurrentValue().setScale(1, RoundingMode.HALF_UP)).isEqualTo(BigDecimal.valueOf(1000.0));
        assertThat(store.getCurrentStock()).isEqualTo(1);

        var requestEntity = new HttpEntity<>(ItemChangeValueRequest.builder()
            .stores(List.of(storeId))
            .costCenter(CostCenterType.HEADQUARTER)
            .newValue(BigDecimal.valueOf(500))
            .build());
        var updateEntity = template.exchange("/v1/item/" + itemNumber + "/change-value", HttpMethod.PUT, requestEntity, ItemChangeValueOverviewResponse.class);
        assertThat(updateEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updateEntity.getBody()).isNotNull();
        body = updateEntity.getBody();
        overview = body.getOverview();
        store = overview.getStores().get(0);
        assertThat(store.getStoreId()).isEqualTo(7800);
        assertThat(store.getStoreName()).isEqualTo("IRMA Shadow");
        assertThat(store.getCurrentValue().setScale(1, RoundingMode.HALF_UP)).isEqualTo(BigDecimal.valueOf(500.0));
        assertThat(store.getCurrentStock()).isEqualTo(1);
    }

    @Test
    void testGetItemDetails() throws IOException {

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("602152")
            .description("iPhone 14 128GB Midnat")
            .costPrice(BigDecimal.valueOf(5995))
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .build());
        mockIrisProductCatalogGet("602152");
        mockShippingGetStoreShipmentByStoreId("7859");

        var responseEntity = template.getForEntity("/v1/item/602152/details?storeId=7859", ItemDetailsResponse.class);

        var response = responseEntity.getBody();
        assertNotNull(response);
        assertThat(response.getMessage()).isEqualTo("Item found");

        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getItemDetails()).isNotNull();
        assertThat(response.getItemDetails().getItemNumber()).isEqualTo("602152");
        assertThat(response.getItemDetails().getEan()).isEqualTo("194253408161");
        assertThat(response.getItemDetails().getItemGroupDescription()).isEqualTo("Terminaler Apple");

        assertThat(response.getTrackingId()).isNotEmpty();

    }

    @DisplayName("Verify that we can get item details from an EAN number")
    @Test
    void testGetItemDetailsByEan() throws IOException {

        mockIrisProductCatalogGet("602152");
        mockIrisProductCatalogGetEan("194253408161");

        var responseEntity = template.getForEntity("/v1/item/ean/194253408161/details", ItemDetailsResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getItemDetails()).isNotNull();
        assertThat(response.getItemDetails().getItemNumber()).isEqualTo("602152");
        assertThat(response.getItemDetails().getDescription()).isEqualTo("iPhone 14 128GB Midnat");
        assertThat(response.getItemDetails().getProductType()).isEqualTo("Terminals");
        assertThat(response.getTrackingId()).isNotEmpty();
    }

    @DisplayName("Verify that we can get item details from an EAN number that has been overriden")
    @Test
    void testGetItemDetailsByEanOverriden() throws IOException {

        mockIrisProductCatalogGet("602152");
        mockIrisProductCatalogGetEan("194253408161");

        eanOverrideRepository.save(EanOverride.builder()
            .ean("204253408161")
            .itemNumber("602152")
            .build());

        var responseEntity = template.getForEntity("/v1/item/ean/204253408161/details", ItemDetailsResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getItemDetails()).isNotNull();
        assertThat(response.getItemDetails().getItemNumber()).isEqualTo("602152");
        assertThat(response.getItemDetails().getDescription()).isEqualTo("iPhone 14 128GB Midnat");
        assertThat(response.getItemDetails().getProductType()).isEqualTo("Terminals");
        assertThat(response.getItemDetails().getEanOverrides()).hasSize(1);
        assertThat(response.getItemDetails().getEanOverrides().get(0)).isEqualTo("204253408161");
        assertThat(response.getTrackingId()).isNotEmpty();
    }

    @DisplayName("Verify that we get EAN2 out")
    @Test
    void testGetItemDetailsByEanAndSeeEan2() throws IOException {

        mockIrisProductCatalogGetEan("6901443364381");

        var responseEntity = template.getForEntity("/v1/item/ean/6901443364381/details", ItemDetailsResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getItemDetails()).isNotNull();
        assertThat(response.getItemDetails().getItemNumber()).isEqualTo("347789");
        assertThat(response.getItemDetails().getDescription()).isEqualTo("Huawei E-3372");
        assertThat(response.getItemDetails().getProductType()).isEqualTo("MBB");
        assertThat(response.getItemDetails().getEan()).isEqualTo("6901443364381");
        assertThat(response.getItemDetails().getEan2()).isEqualTo("6975508990082");
        assertThat(response.getTrackingId()).isNotEmpty();
    }

    @Test
    void testGetItemsInStockForItemNumber() {

        populateLocalStockWith("602152");

        var responseEntity = template.getForEntity("/v1/item/602152/inventory", StoreItemsInStockResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getStoreItems().get(StatusType.SELLABLE)).hasSize(40);
        assertThat(response.getTrackingId()).isNotEmpty();
    }

    @Test
    void testGetItemsInStockForItemNumberAndStoreId() {

        populateLocalStockWith("602152");

        var responseEntity = template.getForEntity("/v1/item/602152/inventory?storeId=7859", StoreItemsInStockResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getStoreItems().get(StatusType.SELLABLE).get(0).getStoreId()).isEqualTo(7859);
        assertThat(response.getStoreItems().get(StatusType.SELLABLE)).hasSize(10);
        assertThat(response.getTrackingId()).isNotEmpty();
    }

    @Test
    void testGetItemsEnRouteForItemNumberAndStoreId() throws IOException {

        mockShippingGetStoreShipmentByStoreId("7859");

        populateLocalStockWith("602152");

        var responseEntity = template.getForEntity("/v1/item/602152/enRoute?storeId=7859", StoreItemsEnRouteResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getStoreItems().get(0).getStoreId()).isEqualTo(7859);
        assertThat(response.getStoreItems().get(0).getItems()).hasSize(12);
        assertThat(response.getTrackingId()).isNotEmpty();
    }

    @Test
    @DisplayName("Create Item detail")
    void testCreateItemDetails() throws IOException {
        mockIrisItemGet("602152");
        mockIrisProductCatalogGet("602152");

        var itemDetails = new ItemDetails();

        itemDetails.setItemNumber("602152");
        itemDetails.setDescription("iPhone 14 128GB Midnat");
        itemDetails.setCostPrice(BigDecimal.valueOf(100));
        itemDetails.setEan("12345");
        itemDetails.setAssortmentStatus(AssortmentStatus.ASSORTMENT);
        itemDetails.setItemGroup("RA09");
        itemDetails.setEstimatedDeliveryDate(LocalDateTime.now());

        var responseEntity = template.postForEntity("/v1/item/details", itemDetails, ItemDetailsResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var itemDetail = itemDetailsRepository.findById("602152").orElse(null);

        assertNotNull(itemDetail);
        assertThat(itemDetail.getItemNumber()).isEqualTo("602152");
        assertThat(itemDetail.getItemGroup()).isEqualTo("RA09");

        var getResponseEntity = template.getForEntity("/v1/item/602152/details", ItemDetailsResponse.class);

        var response = getResponseEntity.getBody();
        assertNotNull(response);
        assertThat(response.getItemDetails().getItemNumber()).isEqualTo("602152");
        assertThat(response.getItemDetails().getItemGroup()).isEqualTo("RA09");
        assertThat(response.getItemDetails().getDescription()).isEqualTo("iPhone 14 128GB Midnat");
        assertThat(response.getItemDetails().getAssortmentStatus()).isEqualTo(AssortmentStatus.ASSORTMENT);
    }

    @Test
    @DisplayName("Update Item detail.")
    void testUpdateItemDetails() throws IOException {
        when(authenticationService.getLoggedInUsername()).thenReturn("test");
        when(authenticationService.getLoggedInEmail()).thenReturn("test@example.com");
        when(authenticationService.isAdmin()).thenReturn(true);
        when(authenticationService.isStoreAdmin()).thenReturn(true);

        mockIrisItemGet("602152");
        mockIrisProductCatalogGet("602152");

        var itemDetails = new ItemDetails();

        itemDetails.setItemNumber("602152");
        itemDetails.setDescription("iPhone 14 128GB Midnat");
        itemDetails.setCostPrice(BigDecimal.valueOf(100));
        itemDetails.setEan("12345");
        itemDetails.setAssortmentStatus(AssortmentStatus.ASSORTMENT);
        itemDetails.setItemGroup("RA09");
        itemDetails.setEstimatedDeliveryDate(LocalDateTime.now());
        itemDetails.setItemSerialType(ItemDetailType.IMEI);

        var responseEntity = template.postForEntity("/v1/item/details", itemDetails, ItemDetailsResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        var request = ItemDetailsUpdateRequest.builder()
            .backOrderAlwaysAllow(Boolean.TRUE)
            .itemReturnTo(ItemReturnToType.Logistikcenteret)
            .backOrderAllow(Boolean.TRUE)
            .itemSerialType(ItemDetailType.SERIALNO)
            .comment("Test comment")
            .build();
        template.exchange("/v1/item/details/" + "602152", HttpMethod.PUT, new HttpEntity<>(request), ItemDetailsResponse.class);
        var itemDetail = itemDetailsRepository.findById("602152").orElse(null);
        assertNotNull(itemDetail);
        assertThat(itemDetail.getItemNumber()).isEqualTo("602152");
        assertThat(itemDetail.getItemGroup()).isEqualTo("RA09");
        assertThat(itemDetail.getBackOrderAlwaysAllow()).isEqualTo(Boolean.TRUE);
        assertThat(itemDetail.getItemReturnTo()).isEqualTo(ItemReturnToType.Logistikcenteret);
        assertThat(itemDetail.getBackOrderAllow()).isEqualTo(Boolean.TRUE);
        assertThat(itemDetail.getItemSerialType()).isEqualTo(ItemDetailType.SERIALNO);
        assertThat(itemDetail.getComment()).isEqualTo("Test comment");
    }

    @Test
    @DisplayName("Update Item detail with a too long comment.")
    void testUpdateItemDetailsWithTooLongComment() throws IOException {
        mockIrisItemGet("602152");
        mockIrisProductCatalogGet("602152");

        var itemDetails = new ItemDetails();

        itemDetails.setItemNumber("602152");
        itemDetails.setDescription("iPhone 14 128GB Midnat");
        itemDetails.setCostPrice(BigDecimal.valueOf(100));
        itemDetails.setEan("12345");
        itemDetails.setAssortmentStatus(AssortmentStatus.ASSORTMENT);
        itemDetails.setItemGroup("RA09");
        itemDetails.setEstimatedDeliveryDate(LocalDateTime.now());
        itemDetails.setItemSerialType(ItemDetailType.IMEI);

        var responseEntity = template.postForEntity("/v1/item/details", itemDetails, ItemDetailsResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        var request = ItemDetailsUpdateRequest.builder()
            .backOrderAlwaysAllow(Boolean.TRUE)
            .itemReturnTo(ItemReturnToType.Logistikcenteret)
            .backOrderAllow(Boolean.TRUE)
            .itemSerialType(ItemDetailType.SERIALNO)
            .comment("Test comment that are longer than 255 characters, " +
                "since we do not support that based on the length in the database. " +
                "We really need to check that this is too long for 255, we are slowly hitting the limit, " +
                "I guess we aim for around 256, which we have hit NOW")
            .build();
        var response = template.exchange("/v1/item/details/" + "602152", HttpMethod.PUT, new HttpEntity<>(request), ItemDetailsResponse.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());

        var itemDetail = itemDetailsRepository.findById("602152").orElse(null);
        assertNotNull(itemDetail);
        assertThat(itemDetail.getItemNumber()).isEqualTo("602152");
        assertThat(itemDetail.getItemGroup()).isEqualTo("RA09");
        assertThat(itemDetail.getBackOrderAlwaysAllow()).isNull();
        assertThat(itemDetail.getItemReturnTo()).isNull();
        assertThat(itemDetail.getBackOrderAllow()).isNull();
        assertThat(itemDetail.getItemSerialType()).isEqualTo(ItemDetailType.IMEI);
        assertThat(itemDetail.getComment()).isNull();
    }

    @Test
    void testGetItemsInStock() throws IOException {

        mockIrisProductCatalogGetItemGroup("RA09");

        populateLocalStockWith("602152");
        populateLocalStockWith("602153");

        itemGroupRepository.save(ItemGroup.builder().itemGroup("RA09").build());

        var itemDetail = new ItemDetail();

        itemDetail.setItemNumber("602152");
        itemDetail.setCostPrice(BigDecimal.valueOf(100));
        itemDetail.setDescription("iPhone 14 128GB Midnat");
        itemDetail.setEan("12345");
        itemDetail.setItemGroupDescription("Terminaler Apple");
        itemDetail.setAssortmentStatus(AssortmentStatus.ASSORTMENT);
        itemDetail.setItemGroup("RA09");
        itemDetail.setEstimatedDeliveryDate(LocalDateTime.now());

        itemDetailsRepository.save(itemDetail);

        itemDetail.setItemNumber("602153");
        itemDetail.setAssortmentStatus(AssortmentStatus.UNDER_INTRO);
        itemDetail.setDescription("iPhone 14 128GB Grå");

        itemDetailsRepository.save(itemDetail);

        var responseEntity = template.getForEntity("/v1/items/list?storeId=7859&itemGroupId=RA09&page=0&size=3", ItemInventoryResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getInventoryList().get(0).getItemDetails()).isNotNull();
        assertThat(response.getInventoryList().get(0).getItemDetails().getEan()).isNotNull();
        assertThat(response.getInventoryList().get(0).getItemDetails().getItemGroupDescription()).isEqualTo("Terminaler Apple");
        assertThat(response.getPageNumber()).isZero();
        assertThat(response.isLastPage()).isTrue();
        assertThat(response.getInventoryList()).hasSize(2);
        Inventory inventory = response.getInventoryList().stream().filter(item -> item.getItemDetails().getItemNumber().equals("602152")).findFirst().get();
        assertThat(inventory.getStoreItems()).hasSize(1);

        assertThat(inventory.getStoreItems()).containsKey(7859);
        var statusTypeListMap = inventory.getStoreItems().get(7859);

        assertThat(statusTypeListMap.get(StatusType.SELLABLE)).hasSize(10);
        assertThat(response.getTrackingId()).isNotEmpty();
    }

    @Test
    void testGetStockItemAssortmentDetails() {

        itemGroupRepository.save(ItemGroup.builder().itemGroup("RA09").build());

        var itemDetail = new ItemDetail();

        itemDetail.setItemNumber("602152");
        itemDetail.setCostPrice(BigDecimal.valueOf(100));
        itemDetail.setDescription("iPhone 14 128GB Midnat");
        itemDetail.setEan("12345");
        itemDetail.setItemGroupDescription("Terminaler Apple");
        itemDetail.setAssortmentStatus(AssortmentStatus.ASSORTMENT);
        itemDetail.setItemGroup("RA09");
        itemDetail.setEstimatedDeliveryDate(LocalDateTime.now());

        itemDetailsRepository.save(itemDetail);

        itemDetail.setItemNumber("602153");
        itemDetail.setAssortmentStatus(AssortmentStatus.UNDER_INTRO);
        itemDetail.setDescription("iPhone 14 128GB Grå");

        itemDetailsRepository.save(itemDetail);

        itemDetail.setItemNumber("601626");
        itemDetail.setAssortmentStatus(AssortmentStatus.END_OF_SALES);

        itemDetailsRepository.save(itemDetail);

        var responseEntity = template.getForEntity("/v1/items/assortment?storeId=7859&itemGroupId=RA09&page=0&size=3&statuses=ASSORTMENT&statuses=END_OF_SALES", ItemInventoryResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getInventoryList()).hasSize(2);
        assertThat(response.getInventoryList().stream().filter(item -> item.getItemDetails().getItemNumber().equals("602152")).findFirst().get().getItemDetails().getAssortmentStatus()).isEqualTo(AssortmentStatus.ASSORTMENT);

        // Test for ASSORTMENT only
        var response2 = template.getForEntity(
            "/v1/items/assortment?storeId=7859&itemGroupId=RA09&page=0&size=3&statuses=ASSORTMENT",
            ItemInventoryResponse.class
        );

        assertEquals(HttpStatus.OK, response2.getStatusCode());
        var body2 = response2.getBody();
        assertNotNull(body2);
        assertThat(body2.getInventoryList()).hasSize(1);
        assertThat(body2.getInventoryList().get(0).getItemDetails().getAssortmentStatus())
            .isEqualTo(AssortmentStatus.ASSORTMENT);

        // Test for END_OF_SALES only
        var response3 = template.getForEntity(
            "/v1/items/assortment?storeId=7859&itemGroupId=RA09&page=0&size=3&statuses=END_OF_SALES",
            ItemInventoryResponse.class
        );

        assertEquals(HttpStatus.OK, response3.getStatusCode());
        var body3 = response3.getBody();
        assertNotNull(body3);
        assertThat(body3.getInventoryList()).hasSize(1);
        assertThat(body3.getInventoryList().get(0).getItemDetails().getAssortmentStatus())
            .isEqualTo(AssortmentStatus.END_OF_SALES);
    }

    @Test
    void testGetStockItemAssortmentDetailsWIthSearchInput() {

        itemGroupRepository.save(ItemGroup.builder().itemGroup("RA09").build());

        var itemDetail = new ItemDetail();

        itemDetail.setItemNumber("602152");
        itemDetail.setCostPrice(BigDecimal.valueOf(100));
        itemDetail.setDescription("iPhone 14 128GB Midnat");
        itemDetail.setEan("12345");
        itemDetail.setItemGroupDescription("Terminaler Apple");
        itemDetail.setAssortmentStatus(AssortmentStatus.ASSORTMENT);
        itemDetail.setItemGroup("RA09");
        itemDetail.setEstimatedDeliveryDate(LocalDateTime.now());

        itemDetailsRepository.save(itemDetail);

        itemDetail.setItemNumber("602153");
        itemDetail.setAssortmentStatus(AssortmentStatus.ASSORTMENT);
        itemDetail.setDescription("iPhone 14 128GB Grå");

        itemDetailsRepository.save(itemDetail);

        var responseEntity = template.getForEntity("/v1/items/assortment?storeId=7859&searchInput=iPhone 14 128GB Grå&itemGroupId=RA09&page=0&size=3", ItemInventoryResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getInventoryList()).hasSize(1);
    }

    @Test
    void testGetStockItemAssortmentDetailsWithEndOfSalesStatus() {

        itemGroupRepository.save(ItemGroup.builder().itemGroup("RA09").build());

        var itemDetail = new ItemDetail();

        itemDetail.setItemNumber("601626");
        itemDetail.setCostPrice(BigDecimal.valueOf(150));
        itemDetail.setDescription("Samsung Galaxy S21");
        itemDetail.setEan("98765");
        itemDetail.setItemGroupDescription("Terminaler Samsung");
        itemDetail.setAssortmentStatus(AssortmentStatus.END_OF_SALES); // END_OF_SALES here
        itemDetail.setItemGroup("RA09");
        itemDetail.setEstimatedDeliveryDate(LocalDateTime.now());

        itemDetailsRepository.save(itemDetail);

        var responseEntity = template.getForEntity(
            "/v1/items/assortment?storeId=7858&searchInput=601626&page=0&size=3&itemGroupId=RA09",
            ItemInventoryResponse.class);

        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getInventoryList()).isNotEmpty();

        assertThat(
            response.getInventoryList().stream()
                .filter(item -> item.getItemDetails().getItemNumber().equals("601626"))
                .findFirst()
                .get()
                .getItemDetails()
                .getAssortmentStatus()
        ).isEqualTo(AssortmentStatus.END_OF_SALES);
    }


    @Test
    void testGetStockItemAssortmentDetailsWithStoreItem() {

        itemGroupRepository.save(ItemGroup.builder().itemGroup("RA09").build());

        var itemDetail = new ItemDetail();

        itemDetail.setItemNumber("602152");
        itemDetail.setCostPrice(BigDecimal.valueOf(100));
        itemDetail.setDescription("iPhone 14 128GB Midnat");
        itemDetail.setEan("12345");
        itemDetail.setItemGroupDescription("Terminaler Apple");
        itemDetail.setAssortmentStatus(AssortmentStatus.ASSORTMENT);
        itemDetail.setItemGroup("RA09");
        itemDetail.setEstimatedDeliveryDate(LocalDateTime.now());

        itemDetailsRepository.save(itemDetail);

        itemDetail.setItemNumber("602153");
        itemDetail.setAssortmentStatus(AssortmentStatus.ASSORTMENT);
        itemDetail.setDescription("iPhone 14 128GB Grå");

        itemDetailsRepository.save(itemDetail);

        populateLocalStockWith("602152");
        populateLocalStockWith("602153");

        var responseEntity = template.getForEntity("/v1/items/assortment?storeId=7859&searchInput=iPhone 14 128GB Grå&itemGroupId=RA09&page=0&size=3", ItemInventoryResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getInventoryList()).hasSize(1);
        Inventory inventory = response.getInventoryList().get(0);
        var storeItems = inventory.getStoreItems();
        assertThat(storeItems).containsKey(7859);
    }

    @Test
    void testGetInventoryListWithSearchInput() {

        populateLocalStockWith("602152");
        populateLocalStockWith("602153");

        itemGroupRepository.save(ItemGroup.builder().itemGroup("RA09").build());

        var itemDetail = new ItemDetail();

        itemDetail.setItemNumber("602152");
        itemDetail.setCostPrice(BigDecimal.valueOf(100));
        itemDetail.setDescription("iPhone 14 128GB Midnat");
        itemDetail.setEan("12345");
        itemDetail.setItemGroupDescription("Terminaler Apple");
        itemDetail.setAssortmentStatus(AssortmentStatus.ASSORTMENT);
        itemDetail.setItemGroup("RA09");
        itemDetail.setEstimatedDeliveryDate(LocalDateTime.now());

        itemDetailsRepository.save(itemDetail);

        itemDetail.setItemNumber("602153");
        itemDetail.setAssortmentStatus(AssortmentStatus.UNDER_INTRO);
        itemDetail.setDescription("iPhone 14 128GB Grå");

        itemDetailsRepository.save(itemDetail);

        var responseEntity = template.getForEntity("/v1/items/list?storeId=7859&itemGroupId=RA09&searchInput=iPhone&page=0&size=3", ItemInventoryResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getInventoryList()).hasSize(2);
    }

    @Test
    void testGetStockItemDetailsByUnit() throws IOException {

        mockIrisItemGet("602152");
        mockIrisProductCatalogGet("602152");
        mockGetStore(1234);

        var itemDetail = new ItemDetail();

        itemDetail.setItemNumber("602152");
        itemDetail.setCostPrice(BigDecimal.valueOf(100));
        itemDetail.setAssortmentStatus(AssortmentStatus.ASSORTMENT);
        itemDetail.setItemGroup("RA09");
        itemDetail.setEstimatedDeliveryDate(LocalDateTime.now());

        itemDetailsRepository.save(itemDetail);


        // create stock item detail
        var stockItemDetail = new StockItemDetail();
        stockItemDetail.setStockItem(
            StockItem.builder()
                .itemNumber("602152")
                .location(LocationType.IN_STORE)
                .status(StatusType.SELLABLE)
                .storeId(1234)
                .added(LocalDateTime.now())
                .costPrice(BigDecimal.valueOf(100))
                .currentValue(BigDecimal.valueOf(100))
                .build());

        stockItemDetail.setDetail(ItemDetailType.IMEI);
        stockItemDetail.setValue("123456789012345");

        stockItemDetailRepository.save(stockItemDetail);

        var responseEntity = template.getForEntity("/v1/item/IMEI/123456789012345/unit", UnitDetailsResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getUnitDetails()).isNotNull();
        assertThat(response.getUnitDetails().getItemNumber()).isEqualTo("602152");
        assertThat(response.getUnitDetails().getStoreId()).isEqualTo(1234);
        assertThat(response.getUnitDetails().getStoreName()).isEqualTo("YouSee Roskilde");
        assertThat(response.getTrackingId()).isNotEmpty();
    }

    @Test
    void testGetStockItemDetailsByStockItemId() throws IOException {

        mockIrisItemGet("602152");
        mockIrisProductCatalogGet("602152");
        mockGetStore(1234);

        var itemDetail = new ItemDetail();

        itemDetail.setItemNumber("602152");
        itemDetail.setCostPrice(BigDecimal.valueOf(100));
        itemDetail.setAssortmentStatus(AssortmentStatus.ASSORTMENT);
        itemDetail.setItemGroup("RA09");
        itemDetail.setEstimatedDeliveryDate(LocalDateTime.now());

        itemDetailsRepository.save(itemDetail);

        // create stock item detail
        var stockItemDetail = new StockItemDetail();
        stockItemDetail.setStockItem(
            StockItem.builder()
                .itemNumber("602152")
                .location(LocationType.IN_STORE)
                .status(StatusType.SELLABLE)
                .storeId(1234)
                .added(LocalDateTime.now())
                .costPrice(BigDecimal.valueOf(100))
                .currentValue(BigDecimal.valueOf(100))
                .build());

        stockItemDetail.setDetail(ItemDetailType.IMEI);
        stockItemDetail.setValue("123456789012345");

        stockItemDetailRepository.save(stockItemDetail);

        var responseEntity = template.getForEntity("/v1/item/" + stockItemDetail.getStockItem().getId() + "/unit", UnitDetailsResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getUnitDetails()).isNotNull();
        assertThat(response.getUnitDetails().getItemNumber()).isEqualTo("602152");
        assertThat(response.getTrackingId()).isNotEmpty();
    }

    @Test
    void testGetItemGroups() {

        var itemGroup = new ItemGroup();
        itemGroup.setItemGroup("RA09");
        itemGroup.setDescription("Terminaler Apple");


        itemGroupRepository.save(itemGroup);

        var responseEntity = template.getForEntity("/v1/item/groups", ItemGroupsResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();

        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(response.getItemGroups()).isNotNull();
        assertThat(response.getItemGroups()).hasSize(1);
        assertThat(response.getItemGroups().stream().anyMatch(item -> item.getItemGroup().equals("RA09"))).isTrue();
        assertThat(response.getItemGroups().stream().anyMatch(item -> item.getDescription().equals("Terminaler Apple"))).isTrue();
        assertThat(response.getTrackingId()).isNotEmpty();
    }

    @Test
    void testAddItemGroups() {

        var itemGroup = new ItemGroup();
        itemGroup.setItemGroup("RA09");
        var itemGroups = List.of(itemGroup);
        HttpHeaders headers = new HttpHeaders();
        HttpEntity<List<ItemGroup>> entity = new HttpEntity<>(itemGroups, headers);

        var responseEntity = template.postForEntity("/v1/item/groups", entity, ItemGroupsResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
    }

    @Test
    void testRemoveItemGroups() {

        var itemGroup = new ItemGroup();
        itemGroup.setItemGroup("RA09");

        itemGroupRepository.save(itemGroup);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        var itemGroups = new ArrayList<String>();
        itemGroups.add("RA09");

        HttpEntity<String> entity = new HttpEntity(itemGroups, headers);


        var responseEntity = template.exchange("/v1/item/groups", HttpMethod.DELETE, entity, ItemGroupsResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

    }

    @Test
    @DisplayName("Get item group store usage categories")
    void testGetItemGroupStoreUsageCategories() throws IOException {
        mockGetStores();

        itemGroupRepository.save(ItemGroup.builder().itemGroup("RA09").build());

        var responseEntity = template.getForEntity("/v1/item/groups/RA09/store-usage-category", ItemGroupStoreUsageCategoryResponse.class);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).isNotNull();
        assertThat(responseEntity.getBody().getStores()).isNotNull();

        var stores = responseEntity.getBody().getStores();
        assertThat(stores.keySet()).hasSize(1);

        var lowStores = stores.get(UsageCategory.LOW);
        assertThat(lowStores).hasSize(42);

        final var showCaseStore = lowStores.stream().filter(store -> store.getStoreId() == 7817).findFirst().orElseThrow();
        assertThat(showCaseStore.getStoreName()).isEqualTo("IRMA Showcase");
        assertThat(showCaseStore.getUsageCategory()).isNull();
    }

    @Test
    @DisplayName("Update item group store usage categories")
    void testUpdateItemGroupStoreUsageCategories() throws IOException {
        mockGetStores();

        itemGroupRepository.save(ItemGroup.builder().itemGroup("RA09").build());

        final var update = UpdateItemGroupStoreUsageCategory.builder()
            .stores(Map.of(UsageCategory.HIGH, List.of(new StoreUsageCategoryUpdate(7817))))
            .build();
        var responseEntity = template.exchange("/v1/item/groups/RA09/store-usage-category", HttpMethod.PUT, new HttpEntity<>(update), ItemGroupStoreUsageCategoryResponse.class);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).isNotNull();
        assertThat(responseEntity.getBody().getStores()).isNotNull();

        var stores = responseEntity.getBody().getStores();
        assertThat(stores.keySet()).hasSize(2);

        var lowStores = stores.get(UsageCategory.LOW);
        assertThat(lowStores).hasSize(41);

        var highStores = stores.get(UsageCategory.HIGH);
        assertThat(highStores).hasSize(1);

        final var showCaseStore = highStores.stream().filter(store -> store.getStoreId() == 7817).findFirst().orElseThrow();
        assertThat(showCaseStore.getStoreName()).isEqualTo("IRMA Showcase");
        assertThat(showCaseStore.getUsageCategory()).isNull();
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

    private void mockIrisProductCatalogGetEan(final String ean) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/item-catalog/ean/" + ean))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/product-catalog-" + ean + ".json"))));
    }

    private void mockIrisProductCatalogGetItemGroup(final String itemGroup) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/item-group/" + itemGroup))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/product-catalog-itemgroup-" + itemGroup + ".json"))));

    }

    private void mockShippingGetStoreShipmentByStoreId(final String storeId) throws IOException {
        stubFor(get(urlEqualTo("/mockShipping/v1/shipment/store/shipments?storeId=" + storeId))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/shipping/store-shipment.json"))));
    }

    private void mockIrisItemGet(final String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/stock-item/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/" + itemNumber + ".json"))));
    }

    private void populateLocalStockWith(final String itemNumber) {
        var storeIds = List.of(7859, 7866, 7873, 7875);

        for (var storeId : storeIds) {
            for (int i = 0; i < 10; i++) {
                var stockItem = StockItem.builder()
                    .itemNumber(itemNumber)
                    .storeId(storeId)
                    .added(LocalDateTime.now())
                    .costPrice(BigDecimal.ONE)
                    .currentValue(BigDecimal.ONE)
                    .location(LocationType.IN_STORE)
                    .status(StatusType.SELLABLE)
                    .build();
                stockItem.getItemDetails().add(StockItemDetail.builder()
                    .stockItem(stockItem)
                    .detail(ItemDetailType.IMEI)
                    .value("123456789012345")
                    .build());

                stockItemRepository.save(stockItem);
            }
        }
    }

    private static void mockGetStores() throws IOException {
        stubFor(get(urlEqualTo("/mockStore/v1/store"))
            .willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(Files.readAllBytes(Paths.get("src/test/resources/responses/store/stores.json")))));
    }


    private void mockGetStore(Integer storeId) throws IOException {
        stubFor(get(urlEqualTo("/mockStore/v1/store/" + storeId))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/store/store-" + storeId + ".json"))));
    }
}
