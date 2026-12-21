package dk.nuuday.smrbo.stock.controllers;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.mappers.ItemDetailsMapper;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.ItemChangeValueOverviewResponse;
import dk.nuuday.smrbo.stock.model.item.ItemChangeValueRequest;
import dk.nuuday.smrbo.stock.model.item.ItemDetailHistoryResponse;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemDetails;
import dk.nuuday.smrbo.stock.model.item.ItemDetailsResponse;
import dk.nuuday.smrbo.stock.model.item.ItemDetailsUpdateRequest;
import dk.nuuday.smrbo.stock.model.item.ItemGroups;
import dk.nuuday.smrbo.stock.model.item.ItemGroupsResponse;
import dk.nuuday.smrbo.stock.model.item.ItemInventoryResponse;
import dk.nuuday.smrbo.stock.model.item.ScanItemResponse;
import dk.nuuday.smrbo.stock.model.item.StoreItem;
import dk.nuuday.smrbo.stock.model.item.StoreItemEnRoute;
import dk.nuuday.smrbo.stock.model.item.StoreItemsEnRouteResponse;
import dk.nuuday.smrbo.stock.model.item.StoreItemsInStockResponse;
import dk.nuuday.smrbo.stock.model.item.StoreItemsStatusResponse;
import dk.nuuday.smrbo.stock.model.item.UnitDetailsResponse;
import dk.nuuday.smrbo.stock.model.replenisment.ItemGroupStoreUsageCategoryResponse;
import dk.nuuday.smrbo.stock.model.replenisment.UpdateItemGroupStoreUsageCategory;
import dk.nuuday.smrbo.stock.model.stock.StoreItemSupplyByStatus;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.ItemGroupRepository;
import dk.nuuday.smrbo.stock.services.ItemChangeValueService;
import dk.nuuday.smrbo.stock.services.ItemDetailService;
import dk.nuuday.smrbo.stock.services.ItemGroupStoreUsageCategoryService;
import dk.nuuday.smrbo.stock.services.ItemScannerService;
import dk.nuuday.smrbo.stock.services.StockItemService;
import dk.nuuday.smrbo.stock.services.StoreItemService;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.EnumMap;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@Tag(name = "Item")
@RequestMapping(path = {"/v1"})
@Slf4j
@RequiredArgsConstructor
@Validated
public class ItemController {
    public static final String ITEM_NOT_FOUND_ERROR = "Item not found";
    private static final String ITEM_FOUND_MESSAGE = "Item found";

    private final ItemGroupStoreUsageCategoryService itemGroupStoreUsageCategoryService;
    private final ItemDetailsRepository itemDetailsRepository;
    private final ItemGroupRepository itemGroupRepository;
    private final ItemDetailsMapper itemDetailsMapper;
    private final StoreItemService storeItemService;
    private final ItemScannerService itemScannerService;
    private final ItemDetailService itemDetailService;
    private final Tracer tracer;
    private final ItemChangeValueService itemChangeValueService;
    private final StockItemService stockItemService;

    @GetMapping(path = "/item/scan/{identifier}", produces = "application/json")
    @Operation(summary = "Find an item or item detail by EAN, IMEI or serial number", operationId = "scanItem")
    public ResponseEntity<ScanItemResponse> scanItem(@Parameter(example = "194252707203", required = true)
                                                     @PathVariable final String identifier,
                                                     @Parameter(description = "Optional storeId to get the stores item value")
                                                     @RequestParam(value = "storeId", required = false) final Integer storeId) throws InternalErrorException {

        log.info(">>> scanItem identifier {}, storeId {}", identifier, storeId);

        final var scanItemResponse = itemScannerService.scanItem(identifier, storeId);

        if (scanItemResponse.getResult() == Result.SUCCESS) {
            log.info("<<< scanItem returning {}", scanItemResponse);
            return ResponseEntity.ok(scanItemResponse);
        } else {
            log.info("<<< scanItem returning input error {}", scanItemResponse);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(scanItemResponse);
        }
    }

    @GetMapping(path = "/item/{itemNumber}/details", produces = "application/json")
    @Operation(summary = "Show details of an item by item number", operationId = "getItemDetails")
    public ResponseEntity<ItemDetailsResponse> itemDetails(@Parameter(description = "Item number to lookup", example = "602152", required = true)
                                                           @PathVariable final String itemNumber,
                                                           @Parameter(description = "Optional storeId to get the stores item value")
                                                           @RequestParam(value = "storeId", required = false) final Integer storeId) throws InputErrorException, InternalErrorException {

        log.info(">>> getItemDetails itemNumber {}, storeId {}", itemNumber, storeId);

        final var itemDetails = storeItemService.itemDetailsBuilder(itemNumber, storeId);

        if (itemDetails != null) {
            log.info("<<< getItemDetails returning {}", itemDetails);
            final var itemDetailsResponse = ItemDetailsResponse.builder()
                .itemDetails(itemDetails)
                .trackingId(getTrackingId())
                .message(ITEM_FOUND_MESSAGE)
                .result(Result.SUCCESS)
                .build();
            return ResponseEntity.ok(itemDetailsResponse);
        }

        log.info("<<< getItemDetails returning item not found {}", itemNumber);
        throw new InputErrorException(ITEM_NOT_FOUND_ERROR);
    }

    @GetMapping(path = "/item/{itemNumber}/history", produces = "application/json")
    @Operation(summary = "Get the history from an item detail", operationId = "getItemDetailHistory")
    public ResponseEntity<ItemDetailHistoryResponse> itemDetails(@Parameter(description = "Item number to lookup", example = "602152", required = true)
                                                                 @PathVariable final String itemNumber,
                                                                 @Parameter(description = "Page number ", example = "0")
                                                                 @RequestParam(required = false) final Integer page,
                                                                 @Parameter(description = "Page size", example = "100")
                                                                 @RequestParam(required = false) final Integer size,
                                                                 @Parameter(description = "Sort direction", example = "DESC")
                                                                 @RequestParam(required = false, defaultValue = "DESC") final Sort.Direction sortDirection) {

        return ResponseEntity.ok(itemDetailService.getItemDetailHistory(itemNumber, page, size, sortDirection));
    }

    @GetMapping(path = "/item/{itemNumber}/change-value", produces = "application/json")
    @Operation(summary = "Load details needed to make request to change stock value", operationId = "getItemChangeValueOverview")
    public ResponseEntity<ItemChangeValueOverviewResponse> getItemChangeValueOverview(@Parameter(description = "Item number to lookup", example = "602152", required = true)
                                                                                      @PathVariable final String itemNumber) throws InputErrorException {

        return ResponseEntity.ok(itemChangeValueService.getItemChangeValueOverview(itemNumber, getTrackingId()));
    }

    @PutMapping(path = "/item/{itemNumber}/change-value", produces = "application/json")
    @Operation(summary = "Load details needed to make request to change stock value", operationId = "changeItemValue")
    public ResponseEntity<ItemChangeValueOverviewResponse> changeItemValue(@Parameter(description = "Item number to lookup", example = "602152", required = true)
                                                                           @PathVariable final String itemNumber,
                                                                           @Parameter(description = "Details about the value change", required = true)
                                                                           @RequestBody @Valid final ItemChangeValueRequest request) throws InputErrorException, InternalErrorException {

        return ResponseEntity.ok(itemChangeValueService.changeItemValue(itemNumber, request, getTrackingId()));
    }

    @GetMapping(path = "/item/ean/{ean}/details", produces = "application/json")
    @Operation(summary = "show details if an item by item number", operationId = "getItemDetailsByEan")
    public ResponseEntity<ItemDetailsResponse> getItemDetailsByEan(@Parameter(example = "194253374992", required = true)
                                                                   @PathVariable final String ean,
                                                                   @Parameter(description = "Optional storeId to get the stores item value")
                                                                   @RequestParam(value = "storeId", required = false) final Integer storeId) throws InputErrorException, InternalErrorException {
        log.info(">>> getItemDetailsByEan ean {}, storeId {}", ean, storeId);

        final var itemDetails = storeItemService.itemDetailsByEanBuilder(ean, storeId);

        if (itemDetails != null) {
            log.info("<<< getItemDetailsByEan returning {}", itemDetails);
            final var itemDetailsResponse = ItemDetailsResponse.builder()
                .itemDetails(itemDetails)
                .trackingId(getTrackingId())
                .message(ITEM_FOUND_MESSAGE)
                .result(Result.SUCCESS)
                .build();
            return ResponseEntity.ok(itemDetailsResponse);
        }

        log.info("<<< getItemDetailsByEan returning item not found {}", ean);
        throw new InputErrorException(ITEM_NOT_FOUND_ERROR);
    }

    @GetMapping(path = "/item/barcode/{barcode}", produces = "application/json")
    @Operation(summary = "show itemNumber of the product in stock", operationId = "getItemLookup")
    public ResponseEntity<ItemDetailsResponse> getItemLookup(@Parameter(example = "194252030202", required = true)
                                                                   @PathVariable final String barcode) {
        log.info(">>> getItemLookup barcode {}", barcode);

        final var stockItemServiceItemLookup = stockItemService.getItemLookup(barcode);

        if (stockItemServiceItemLookup.getResult() == Result.SUCCESS) {
            log.info("<<< scanItem returning {}", stockItemServiceItemLookup);
            return ResponseEntity.ok(stockItemServiceItemLookup);
        } else {
            log.info("<<< scanItem returning input error {}", stockItemServiceItemLookup);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(stockItemServiceItemLookup);
        }
    }

    @PostMapping(path = "/item/details", produces = "application/json")
    @Operation(summary = "Create item details")
    public ResponseEntity<ItemDetailsResponse> createItemDetails(@RequestBody final ItemDetails itemDetails) {
        try {
            log.info(">>> createItemDetails {}", itemDetails);
            final var itemDetail = itemDetailsMapper.updateItemDetailsToItemDetail(itemDetails);
            itemDetailsRepository.save(itemDetail);
            log.info("<<< createItemDetails");
            return ResponseEntity.ok(ItemDetailsResponse.builder()
                .itemDetails(itemDetails)
                .trackingId(getTrackingId())
                .message("Item detail added.")
                .itemDetails(itemDetails)
                .result(Result.SUCCESS)
                .build());
        } catch (Exception e) {
            log.error("Error creating item details", e);
            return ResponseEntity.badRequest().build();
        }
    }

    @PutMapping(path = "/item/details/{itemNumber}", produces = "application/json")
    @Operation(summary = "Update item details")
    public ResponseEntity<ItemDetailsResponse> updateItemDetails(
        @Parameter(example = "602152", required = true)
        @PathVariable final String itemNumber,
        @RequestBody @Valid final ItemDetailsUpdateRequest request) throws InputErrorException, InternalErrorException {
        log.info(">>> updateItemDetails, itemNumber {}", itemNumber);
        var itemDetails = itemDetailService.updateItemDetails(itemNumber, request);
        log.info("<<< updateItemDetails");
        return ResponseEntity.ok(ItemDetailsResponse.builder()
            .itemDetails(itemDetails)
            .trackingId(getTrackingId())
            .message("Item detail updated.")
            .itemDetails(itemDetails)
            .result(Result.SUCCESS)
            .build());
    }


    @GetMapping(path = "/item/groups", produces = "application/json")
    @Operation(summary = "Get all item groups")
    public ResponseEntity<ItemGroupsResponse> getItemGroups() {
        log.info(">>> getItemGroups");
        final List<ItemGroups> itemGroups = storeItemService.getGroups();
        log.info("<<< getItemGroups returning {} groups", itemGroups.size());
        log.debug("<<< getItemGroups returning {}", itemGroups);
        return ResponseEntity.ok(ItemGroupsResponse.builder()
            .itemGroups(itemGroups)
            .trackingId(getTrackingId())
            .message("Item groups found")
            .result(Result.SUCCESS)
            .build());
    }

    @GetMapping(path = "/item/groups/{itemGroup}/store-usage-category", produces = "application/json")
    @Operation(summary = "Get the store usage category for an item group", operationId = "getItemGroupStoreUsageCategory")
    public ResponseEntity<ItemGroupStoreUsageCategoryResponse> getItemGroupStoreUsageCategory(@Parameter(description = "Item group to fetch store categories for", required = true)
                                                                                              @PathVariable("itemGroup") final String itemGroup) throws InputErrorException {
        log.info(">>> getItemGroupStoreUsageCategory");
        final var stores = itemGroupStoreUsageCategoryService.getGroupedStores(itemGroup);
        return ResponseEntity.ok(ItemGroupStoreUsageCategoryResponse.builder()
            .stores(stores)
            .trackingId(getTrackingId())
            .message("Item groups store categories found")
            .result(Result.SUCCESS)
            .build());
    }

    @PutMapping(path = "/item/groups/{itemGroup}/store-usage-category", produces = "application/json")
    @Operation(summary = "Get the store usage category for an item group", operationId = "updateItemGroupStoreUsageCategory")
    public ResponseEntity<ItemGroupStoreUsageCategoryResponse> updateItemGroupStoreUsageCategory(@Parameter(description = "Item group to fetch store categories for", required = true)
                                                                                                 @PathVariable("itemGroup") final String itemGroup,
                                                                                                 @Parameter(description = "Store usage category to update", required = true)
                                                                                                 @RequestBody @Valid final UpdateItemGroupStoreUsageCategory request) throws InputErrorException {
        log.info(">>> updateItemGroupStoreUsageCategory");
        final var stores = itemGroupStoreUsageCategoryService.updateStoresGrouping(itemGroup, request);
        return ResponseEntity.ok(ItemGroupStoreUsageCategoryResponse.builder()
            .stores(stores)
            .trackingId(getTrackingId())
            .message("Item groups store categories updated")
            .result(Result.SUCCESS)
            .build());
    }

    @PostMapping(path = "/item/groups", produces = "application/json")
    @Operation(summary = "Create item groups")
    public ResponseEntity<Void> updateItemGroups(@RequestBody final List<ItemGroups> itemGroups) {
        log.info(">>> updateItemGroups");
        // update item groups in itemGroup database
        final var itemGroupList = itemDetailsMapper.itemGroupsToItemGroup(itemGroups);
        itemGroupRepository.saveAll(itemGroupList);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping(path = "/item/groups", produces = "application/json")
    @Operation(summary = "Delete item groups")
    public ResponseEntity<Void> deleteItemGroups(@RequestBody final List<String> itemGroups) {
        log.info(">>> deleteItemGroups");
        // delete item groups in itemGroup database
        itemGroupRepository.deleteAllById(itemGroups);
        return ResponseEntity.ok().build();
    }

    @GetMapping(path = "/item/{itemNumber}/inventory", produces = "application/json")
    @Operation(summary = "Get all local store items by item number")
    public ResponseEntity<StoreItemsInStockResponse> getLocalStoreItems(
        @Parameter(description = "Item number to filter on", example = "602152")
        @PathVariable final String itemNumber,
        @Parameter(description = "Store id to filter on", example = "7859")
        @RequestParam(required = false) final Integer storeId) {
        log.info(">>> getLocalStoreItems itemNumber {}", itemNumber);

        final List<StoreItem> localStoreItems = storeItemService.itemsInStock(storeId, List.of(itemNumber), null);

        EnumMap<StatusType, List<StoreItem>> storeItemsMap = new EnumMap<>(StatusType.class);
        storeItemsMap.putAll(localStoreItems.stream().collect(Collectors.groupingBy(StoreItem::getStatus)));

        log.info("<<< getLocalStoreItems returning {} items", localStoreItems.size());
        log.debug("<<< getLocalStoreItems returning {}", localStoreItems);
        return ResponseEntity.ok(StoreItemsInStockResponse.builder()
            .storeItems(storeItemsMap)
            .trackingId(getTrackingId())
            .message("Local store items found")
            .result(Result.SUCCESS)
            .build());
    }

    @GetMapping(path = "/item/{itemNumber}/count", produces = "application/json")
    @Operation(summary = "Get number of items in stock by by status", operationId = "getItemCountGroupedByStatus")
    public ResponseEntity<StoreItemsStatusResponse> getItemCountGroupedByStatus(
        @Parameter(description = "Item number to filter on", example = "600888")
        @PathVariable final String itemNumber,
        @Parameter(description = "Store id to filter on", example = "7859")
        @RequestParam(required = false) final Integer storeId) {
        log.info(">>> getItemCountGroupedByStatus itemNumber {}, storeId {}", itemNumber, storeId);

        final var localStoreItems = storeItemService.countItemByStatus(storeId, itemNumber);

        EnumMap<StatusType, Integer> storeItemsMap = new EnumMap<>(StatusType.class);
        storeItemsMap.putAll(localStoreItems.stream()
            .collect(Collectors.toMap(StoreItemSupplyByStatus::getStatus, StoreItemSupplyByStatus::getSupplyCount)));

        log.info("<<< getItemCountGroupedByStatus returning {}", localStoreItems);
        return ResponseEntity.ok(StoreItemsStatusResponse.builder()
            .items(storeItemsMap)
            .trackingId(getTrackingId())
            .message("Returning stock count by status")
            .result(Result.SUCCESS)
            .build());
    }

    //items en route
    @GetMapping(path = "/item/{itemNumber}/enRoute", produces = "application/json")
    @Operation(summary = "Get all items on the way by item number")
    public ResponseEntity<StoreItemsEnRouteResponse> getItemsEnRoute(
        @Parameter(description = "Item number to filter on", example = "602152")
        @PathVariable final String itemNumber,
        @Parameter(description = "Store id to filter on", example = "7859")
        @RequestParam(required = false) Integer storeId) {
        log.info(">>> getItemsEnRoute itemNumber {} and storeId {}", itemNumber, storeId);

        final List<StoreItemEnRoute> itemsEnRoute = storeItemService.itemsInTransit(storeId, itemNumber);

        log.info("<<< getItemsEnRoute returning {} items", itemsEnRoute.size());
        log.debug("<<< getItemsEnRoute returning {}", itemsEnRoute);
        return ResponseEntity.ok(StoreItemsEnRouteResponse.builder()
            .storeItems(itemsEnRoute)
            .trackingId(getTrackingId())
            .message("Items en route found")
            .result(Result.SUCCESS)
            .build());
    }


    @GetMapping(path = "/items/list", produces = "application/json")
    @Operation(summary = "A collection of items in local stock by store id")
    public ResponseEntity<ItemInventoryResponse> itemsInLocalStock(
        @Parameter(description = "Item group to filter on", example = "RA09")
        @RequestParam(required = false) final String itemGroupId,
        @Parameter(description = "Store id to filter on", example = "7859")
        @RequestParam(required = false) final Integer storeId,
        @Parameter(description = "full text search by itemNumber or name (description)", example = "602152")
        @RequestParam(required = false) final String searchInput,
        @Parameter(description = "Assortment to filter on", example = "ASSORTMENT")
        @RequestParam(required = false) final AssortmentStatus assortment,
        @Parameter(description = "Status to filter on", example = "SELLABLE")
        @RequestParam(required = false) final StatusType status,
        @Parameter(description = "Page number to filter on", example = "0")
        @RequestParam @NotNull final Integer page,
        @Parameter(description = "Page size to filter on", example = "10")
        @RequestParam @Min(1) @Max(100) final Integer size,
        @Parameter(description = "Sort by field", example = "description")
        @RequestParam(required = false, defaultValue = "description") final String sortBy,
        @Parameter(description = "Sort direction", example = "ASC")
        @RequestParam(required = false, defaultValue = "ASC") final Sort.Direction sortDirection) {
        log.info(">>> itemsInLocalStock itemGroup {}, searchInput {}, assortment {}, storeId {}", itemGroupId, searchInput, assortment, storeId);

        final var pageRequest = PageRequest.of(page, size, Sort.by(new Sort.Order(sortDirection, sortBy)));
        final var itemsInStockResponse = storeItemService.storeItemInventory(itemGroupId, storeId, status, searchInput, assortment, pageRequest);

        log.info("<<< itemsInLocalStock returning {} items", itemsInStockResponse.getInventoryList().size());
        log.debug("<<< itemsInLocalStock returning {}", itemsInStockResponse.getInventoryList());
        itemsInStockResponse.setTrackingId(getTrackingId());

        return ResponseEntity.ok(itemsInStockResponse);
    }

    @GetMapping(path = "/items/assortment", produces = "application/json")
    @Operation(summary = "Item details for a collection of items that the store has for sale for a given item group")
    public ResponseEntity<ItemInventoryResponse> itemAssortmentDetails(
        @Parameter(description = "Item group to filter on", example = "RA09")
        @RequestParam(required = false) final String itemGroupId,
        @Parameter(description = "Store id to filter on", example = "7859")
        @RequestParam(required = false) final Integer storeId,
        @Parameter(description = "Full text search by itemNumber or name (description)", example = "602152")
        @RequestParam(required = false) final String searchInput,
        @Parameter(description = "Page number to filter on", example = "0")
        @RequestParam @NotNull final Integer page,
        @Parameter(description = "Page size to filter on", example = "10")
        @RequestParam @Min(1) @Max(100) final Integer size,
        @Parameter(description = "Sort by field", example = "description")
        @RequestParam(required = false, defaultValue = "description") final String sortBy,
        @Parameter(description = "Sort direction", example = "ASC")
        @RequestParam(required = false, defaultValue = "ASC") final Sort.Direction sortDirection,
        @Parameter(description = "Assortment Status to filter on", example = "ASSORTMENT")
        @RequestParam(required = false) final List<AssortmentStatus> statuses) {

        log.info(">>> findAll itemGroup {}, storeId {}", itemGroupId, storeId);
        final var response = storeItemService.findStoreItemAssortment(itemGroupId, storeId, searchInput, page, size, sortBy, sortDirection, statuses);
        log.info("<<< findAll returning {} items", response.getInventoryList().size());
        response.setTrackingId(getTrackingId());

        return ResponseEntity.ok(response);
    }

    @GetMapping(path = "/item/{type}/{value}/unit", produces = "application/json")
    @Operation(summary = "Get product details for a unit")
    public ResponseEntity<UnitDetailsResponse> itemDetailsUnit(
        @Parameter(description = "Type of value to filter on", example = "IMEI")
        @PathVariable final ItemDetailType type,
        @Parameter(description = "Value to filter on", example = "353005116350952")
        @PathVariable final String value) throws InputErrorException, InternalErrorException {
        log.info(">>> itemDetailsUnit type {} value {}", type, value);

        final var unitDetails = storeItemService.getUnitDetails(type, value);

        log.info("<<< itemDetailsUnit returning {}", unitDetails);
        final var response = UnitDetailsResponse.builder()
            .unitDetails(unitDetails)
            .trackingId(getTrackingId())
            .message(ITEM_FOUND_MESSAGE)
            .result(Result.SUCCESS)
            .build();

        return ResponseEntity.ok(response);
    }

    @GetMapping(path = "/item/{stockItemId}/unit", produces = "application/json")
    @Operation(summary = "Get product details for a specific stock item")
    public ResponseEntity<UnitDetailsResponse> getUnitDetailsFromStockItemId(
        @Parameter(description = "The id of the stock item", example = "1231")
        @PathVariable final Long stockItemId) throws InputErrorException, InternalErrorException {
        log.info(">>> getUnitDetailsFromStockItemId stockItemId {}", stockItemId);

        final var unitDetails = storeItemService.getUnitDetailsFromStockItemId(stockItemId);

        log.info("<<< getUnitDetailsFromStockItemId returning {}", unitDetails);
        final var response = UnitDetailsResponse.builder()
            .unitDetails(unitDetails)
            .trackingId(getTrackingId())
            .message(ITEM_FOUND_MESSAGE)
            .result(Result.SUCCESS)
            .build();

        return ResponseEntity.ok(response);
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }
}
