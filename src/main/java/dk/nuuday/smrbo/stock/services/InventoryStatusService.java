package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.security.AuthenticationService;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.InventoryStatus;
import dk.nuuday.smrbo.stock.entities.InventoryStatusItem;
import dk.nuuday.smrbo.stock.entities.ItemGroup;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.mappers.InventoryItemDetailsMapper;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.frontend.FrontendNotification;
import dk.nuuday.smrbo.stock.model.inventory.CompleteInventoryStatusRequest;
import dk.nuuday.smrbo.stock.model.inventory.ConfigureInventoryStatusResponse;
import dk.nuuday.smrbo.stock.model.inventory.CountedBy;
import dk.nuuday.smrbo.stock.model.inventory.GetInventoryStatusItemsResponse;
import dk.nuuday.smrbo.stock.model.inventory.InventoryCategoryStatusCount;
import dk.nuuday.smrbo.stock.model.inventory.InventoryCountStatus;
import dk.nuuday.smrbo.stock.model.inventory.InventoryItemCategory;
import dk.nuuday.smrbo.stock.model.inventory.InventoryItemDetails;
import dk.nuuday.smrbo.stock.model.inventory.InventoryItemStatus;
import dk.nuuday.smrbo.stock.model.inventory.InventoryScanResponse;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusItemCountChangeResponse;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusItemDetails;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusListItem;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusResponse;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusSummary;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusType;
import dk.nuuday.smrbo.stock.model.inventory.ListInventoryStatusResponse;
import dk.nuuday.smrbo.stock.model.inventory.Status;
import dk.nuuday.smrbo.stock.model.inventory.StatusScanResult;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemDetails;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.ScanItemResult;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.repositories.InventoryStatusItemRepository;
import dk.nuuday.smrbo.stock.repositories.InventoryStatusRepository;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.ItemGroupRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemDetailRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.async.AsyncInventoryStatusService;
import dk.nuuday.smrbo.stock.services.facade.StoreFacadeService;
import dk.nuuday.smrbo.stock.utils.SerialDetailUtils;
import io.micrometer.common.util.StringUtils;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Nullable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class InventoryStatusService {
    public static final String ITEM_NOT_PART_OF_STATUS_ERROR = "itemNumber is not part of this inventory status";
    private final InventoryStatusRepository inventoryStatusRepository;
    private final ItemGroupRepository itemGroupRepository;
    private final ItemDetailsRepository itemDetailsRepository;
    private final AuthenticationService authenticationService;
    private final FrontendNotifierService frontendNotifierService;
    private final ItemScannerService itemScannerService;
    private final InventoryStatusItemRepository inventoryStatusItemRepository;
    private final StoreItemService storeItemService;
    private final AsyncInventoryStatusService asyncInventoryStatusService;
    private final StoreFacadeService storeFacadeService;
    private final Tracer tracer;
    private final StockItemDetailRepository stockItemDetailRepository;
    private final InventoryItemDetailsMapper inventoryItemDetailsMapper;
    private final StockItemService stockItemService;
    private final StockItemRepository stockItemRepository;
    private final AccountingEventService accountingEventService;

    @Transactional
    public ConfigureInventoryStatusResponse createInventoryStatus(final Integer storeId, final InventoryStatusType statusType) {

        final var inventoryStatus = InventoryStatus.builder()
            .storeId(storeId)
            .status(Status.CREATING)
            .statusType(statusType)
            .build();

        if (statusType == InventoryStatusType.FULL) {
            final var allItemGroups = itemGroupRepository.findAll().stream().map(ItemGroup::getItemGroup).toList();
            inventoryStatus.setItemGroups(allItemGroups);
            inventoryStatusRepository.saveAndFlush(inventoryStatus);
            asyncInventoryStatusService.addItemGroupsToExpectedList(inventoryStatus, allItemGroups);
        } else {
            inventoryStatusRepository.save(inventoryStatus);
        }

        return getResponse(storeId, inventoryStatus, "Inventory status created");
    }

    public InventoryStatusSummary getInventoryStatusSummary(final Integer storeId, final Long id) throws InputErrorException {
        final var inventoryStatus = getInventoryStatus(storeId, id);

        final var categoryCounts = inventoryStatusItemRepository.getInventoryCategoryStatusCount(id, StatusType.REMOVE_STATUSES);
        final var categoryCountsMap = categoryCounts.stream()
            .collect(Collectors.toMap(InventoryCategoryStatusCount::getInventoryItemCategory,
                count -> InventoryCountStatus.builder()
                    .countedQuantity(count.getCountedQuantity())
                    .expectedQuantity(count.getExpectedQuantity())
                    .missingQuantity(count.getMissingQuantity())
                    .adjustedQuantity(count.getAdjustedQuantity())
                    .build()));

        // Summarize cost difference from categoryCounts list
        final var costDifference = categoryCounts.stream()
            .map(InventoryCategoryStatusCount::getCostDifference)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        final var storeName = storeFacadeService.getStore(storeId).getName();

        final var statusSummary = InventoryStatusSummary.builder()
            .id(inventoryStatus.getId())
            .storeId(inventoryStatus.getStoreId())
            .storeName(storeName)
            .status(inventoryStatus.getStatus())
            .statusType(inventoryStatus.getStatusType())
            .createdBy(inventoryStatus.getCreatedBy())
            .createdAt(inventoryStatus.getCreatedAt().toLocalDate())
            .countStatus(categoryCountsMap)
            .notes(inventoryStatus.getNotes())
            .costDifference(costDifference)
            .totalUnexpectedItems(inventoryStatusItemRepository.getItemCountWithUnexpectedQuantity(id))
            .scannerUsers(inventoryStatus.getUsers())
            .build();

        if (inventoryStatus.getStatusType() == InventoryStatusType.PARTIAL) {
            if (inventoryStatus.getItemGroups() != null) {
                statusSummary.setItemGroups(itemGroupRepository.getItemGroupCount(storeId, inventoryStatus.getItemGroups()));
            }
            statusSummary.setItemNumbers(inventoryStatusRepository.getItemNumberCount(inventoryStatus.getItemNumbers(), storeId, StatusType.INCLUDE_IN_STATUS));
        }

        return statusSummary;
    }

    public GetInventoryStatusItemsResponse getInventoryStatusItems(@NotNull final Integer storeId,
                                                                   @NotNull final Long id,
                                                                   @NotNull InventoryItemStatus itemStatus,
                                                                   final CountedBy countedBy,
                                                                   final String itemGroup,
                                                                   final String searchInput,
                                                                   final PageRequest pageRequest) throws InputErrorException {

        // Validate that the inventory status exists
        getInventoryStatus(storeId, id);

        final var countedByUser = countedBy == CountedBy.USER ? authenticationService.getLoggedInUsername() : null;

        var itemsResult = inventoryStatusItemRepository.getItems(id, itemStatus.name(), countedByUser, itemGroup, searchInput != null ? "%" + searchInput + "%" : null, null, pageRequest);
        final var items = itemsResult.getContent();

        final var serialNumbers = items.stream().map(InventoryStatusItemDetails::getSerialValue)
            .filter(serialNumber -> serialNumber != null && !serialNumber.isBlank()).toList();
        if (!serialNumbers.isEmpty()) {
            log.info("Getting stock item details for {} serial numbers", serialNumbers.size());
            final var stockItemDetails = stockItemDetailRepository.getStockItemDetailsByValueIn(serialNumbers);
            for (final var stockItemDetail : stockItemDetails) {
                for (final var item : items) {
                    if (stockItemDetail.getValue().equals(item.getSerialValue())) {
                        item.setStatus(stockItemDetail.getStockItem().getStatus());
                        item.setLocation(stockItemDetail.getStockItem().getLocation());
                    }
                }
            }
            log.info("Got stock item details for {} items", stockItemDetails.size());
        }

        return GetInventoryStatusItemsResponse.builder()
            .inventoryStatuses(items)
            .message("Returning items")
            .pageNumber(itemsResult.getNumber())
            .totalNumberOfItems(itemsResult.getTotalElements())
            .totalNumberOfPages(itemsResult.getTotalPages())
            .pageSize(itemsResult.getSize())
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .build();
    }

    public InventoryScanResponse scanItem(@NotNull final Integer storeId,
                                          @NotNull final Long id,
                                          @NotEmpty final String identifier,
                                          @Nullable final String serialValue,
                                          final boolean triggerNotifications) throws InputErrorException, InternalErrorException {

        log.info("Scanning item with identifier {} and serialValue {}, triggerNotifications {}", identifier, serialValue, triggerNotifications);

        final var inventoryStatus = getInventoryStatus(storeId, id);
        final var itemScanResult = itemScannerService.scanItem(identifier, storeId);
        final var itemDetails = inventoryItemDetailsMapper.toInventoryItemDetails(itemScanResult.getItemDetails(), itemScanResult.getUnitDetails());

        if (StringUtils.isNotEmpty(serialValue)
            && (itemScanResult.getScanResult() == ScanItemResult.SCAN_IMEI_NO
                || itemScanResult.getScanResult() == ScanItemResult.SCAN_SERIAL_NO)) {

            log.info("Scan result was {} but serialValue {} was provided", itemScanResult.getScanResult(), serialValue);

            if (itemScanResult.getScanResult() == ScanItemResult.SCAN_IMEI_NO && !SerialDetailUtils.isValidImei(serialValue)) {
                return buildInputError(StatusScanResult.INVALID_IMEI, storeId, id, itemDetails, serialValue + " is not a valid IMEI number");
            }

            final var existingBySerial = inventoryStatusItemRepository.findFirstByInventoryStatusAndSerialValue(inventoryStatus, serialValue);
            if (existingBySerial.isPresent() && existingBySerial.get().getCountedQuantity() == 1) {
                return buildInputError(StatusScanResult.ITEM_ALREADY_SCANNED, storeId, id, itemDetails, serialValue + " has already been counted");
            }

            final var inventoryStatusItems = inventoryStatusItemRepository.findAllInventoryStatusItemsForSerialMigration(inventoryStatus, itemDetails.getItemNumber());
            if (!inventoryStatusItems.isEmpty()) {
                final var inventoryStatusItem = inventoryStatusItems.getFirst();

                log.info("Found inventory status item with serialValue ' ' and id {}, giving serialValue {}", inventoryStatusItem.getId(), serialValue);
                inventoryStatusItem.setSerialValue(serialValue);
                inventoryStatusItem.setSerialValueAdjusted(true);

                increaseCountedQuantity(inventoryStatusItem);
                itemDetails.setCountedQuantity(inventoryStatusItem.getCountedQuantity());

                if (triggerNotifications) {
                    notifyFrontend(storeId, inventoryStatus);
                }

                return getSuccessResponse(storeId, id, itemDetails, inventoryStatusItem);
            } else {

                log.info("No inventory status item found with serialValue ' ' and itemNumber {}", itemDetails.getItemNumber());
                var unexpectedResponse = addUnexpectedSerialItem(storeId, id, itemDetails.getItemNumber(), serialValue, null, null, triggerNotifications);
                final var addedItemOptional = inventoryStatusItemRepository.findFirstByInventoryStatusAndItemNumberAndSerialValue(inventoryStatus, itemDetails.getItemNumber(), serialValue);
                if (unexpectedResponse.getResult() == Result.SUCCESS && addedItemOptional.isPresent()) {
                    return getSuccessResponse(storeId, id, itemDetails, addedItemOptional.get());
                }

            }
        }

        final var passThroughErrors = List.of(ScanItemResult.SCAN_SERIAL_NO, ScanItemResult.SCAN_IMEI_NO, ScanItemResult.UNKNOWN_ITEM, ScanItemResult.UNKNOWN_IMEI, ScanItemResult.UNKNOWN_EAN);
        if (passThroughErrors.contains(itemScanResult.getScanResult())) {
            final var scanResult = StatusScanResult.valueOf(itemScanResult.getScanResult().name());
            final var message = "Status scan not successful: " + itemScanResult.getScanResult().name();
            return buildInputError(scanResult, storeId, id, itemDetails, message);
        }

        final var itemSerialType = itemDetails.getSerialType();
        boolean nonSerializedItem = itemSerialType == null
                                    || itemSerialType == ItemDetailType.NONE;

        var inventoryItemOptional = nonSerializedItem ? inventoryStatusItemRepository.findByInventoryStatusAndItemNumber(inventoryStatus, itemDetails.getItemNumber())
            : inventoryStatusItemRepository.findFirstByInventoryStatusAndItemNumberAndSerialValue(inventoryStatus, itemDetails.getItemNumber(), identifier);

        if (inventoryStatus.getStatusType() == InventoryStatusType.PARTIAL && inventoryItemOptional.isEmpty() && itemScanResult.getUnitDetails() == null) {
            final var message = "Item is known but not part of this inventory";
            return buildInputError(StatusScanResult.NOT_PART_OF_STATUS, storeId, id, itemDetails, message);
        } else if (inventoryItemOptional.isEmpty()) {

            final var categoryFromProductType = InventoryItemCategory.fromItemDetails(itemDetails.getDescription(), itemDetails.getProductType());
            final var inventoryStatusItem = InventoryStatusItem.builder()
                .inventoryStatus(inventoryStatus)
                .itemNumber(itemDetails.getItemNumber())
                .quantity(0)
                .countedQuantity(1)
                .adjustedQuantity(0)
                .serialType(itemSerialType)
                .category(categoryFromProductType)
                .serialValue(itemSerialType == ItemDetailType.NONE ? null : identifier)
                .build();

            inventoryStatusItemRepository.saveAndFlush(inventoryStatusItem);

            itemDetails.setQuantity(inventoryStatusItem.getQuantity());
            itemDetails.setCountedQuantity(inventoryStatusItem.getCountedQuantity());

            if (triggerNotifications) {
                notifyFrontend(storeId, inventoryStatus);
            }

            return buildInputError(StatusScanResult.UNEXPECTED_ITEM, storeId, id, itemDetails, "Item was not expected in this store");
        }

        final var inventoryStatusItem = inventoryItemOptional.get();
        itemDetails.setQuantity(inventoryStatusItem.getQuantity());
        itemDetails.setCountedQuantity(inventoryStatusItem.getCountedQuantity());

        if (inventoryStatusItem.getSerialType() != ItemDetailType.NONE && inventoryStatusItem.getCountedQuantity() == 1) {
            final var message = "Item is already scanned";
            return buildInputError(StatusScanResult.ITEM_ALREADY_SCANNED, storeId, id, itemDetails, message);
        } else if (inventoryStatusItem.getSerialType() == ItemDetailType.NONE && inventoryStatusItem.getCountedQuantity() >= inventoryStatusItem.getQuantity()) {
            final var message = "Item count was already at " + inventoryStatusItem.getCountedQuantity() + "/" + inventoryStatusItem.getQuantity();
            increaseCountedQuantity(inventoryStatusItem);
            itemDetails.setCountedQuantity(inventoryStatusItem.getCountedQuantity());

            if (triggerNotifications) {
                notifyFrontend(storeId, inventoryStatus);
            }

            return buildInputError(StatusScanResult.EXPECTED_QUANTITY_EXCEEDED, storeId, id, itemDetails, message);
        }

        increaseCountedQuantity(inventoryStatusItem);
        itemDetails.setCountedQuantity(inventoryStatusItem.getCountedQuantity());

        if (triggerNotifications) {
            notifyFrontend(storeId, inventoryStatus);
        }

        return getSuccessResponse(storeId, id, itemDetails, inventoryStatusItem);
    }

    private InventoryScanResponse getSuccessResponse(@NotNull final Integer storeId,
                                                     @NotNull final Long id,
                                                     @NotNull final InventoryItemDetails itemDetails,
                                                     @NotNull final InventoryStatusItem inventoryStatusItem) throws InputErrorException {
        return InventoryScanResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .itemDetails(itemDetails)
            .inventoryStatusSummary(getInventoryStatusSummary(storeId, id))
            .scanResult(StatusScanResult.ITEM_COUNTED)
            .message("Scan successful. Count changed to " + inventoryStatusItem.getCountedQuantity() + "/" + inventoryStatusItem.getQuantity())
            .build();
    }

    private void notifyFrontend(final Integer storeId, final InventoryStatus inventoryStatus) {
        log.info("Sending notification to frontend for storeId {} and inventoryStatus {}", storeId, inventoryStatus.getId());
        frontendNotifierService.sendNotificationToFrontend(FrontendNotification.builder()
            .type("inventoryStatus")
            .storeId(storeId)
            .payload("update:" + inventoryStatus.getId())
            .build());
    }

    private void increaseCountedQuantity(InventoryStatusItem inventoryStatusItem) {
        inventoryStatusItem.setCountedQuantity(inventoryStatusItem.getCountedQuantity() + 1);
        inventoryStatusItemRepository.save(inventoryStatusItem);
    }

    public InventoryStatusItemCountChangeResponse undoLastCounterIncrease(final Integer storeId,
                                                                          final Long id,
                                                                          final String itemNumber) throws InputErrorException {

        final var inventoryStatus = getInventoryStatus(storeId, id);

        final var itemOptional = inventoryStatusItemRepository.findByInventoryStatusAndItemNumber(inventoryStatus, itemNumber);

        if (itemOptional.isEmpty()) {
            throw new InputErrorException(ITEM_NOT_PART_OF_STATUS_ERROR);
        }

        var item = itemOptional.get();

        if (item.getCountedQuantity() <= 0) {
            throw new InputErrorException("Counted quantity is already 0");
        }

        item.setCountedQuantity(nullSafeDecrement(item.getCountedQuantity()));

        inventoryStatusItemRepository.save(item);

        final var updatedDetails = inventoryStatusItemRepository.getItem(item.getId());

        return InventoryStatusItemCountChangeResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Counted quantity changed to " + item.getCountedQuantity())
            .itemDetails(updatedDetails)
            .build();
    }

    private Integer nullSafeDecrement(Integer countedQuantity) {
        if (countedQuantity == null) {
            return 0;
        }
        return countedQuantity - 1;
    }

    public InventoryStatusItemCountChangeResponse resetCountedQuantity(final Integer storeId,
                                                                       final Long id,
                                                                       final String itemNumber,
                                                                       final String serialValue) throws InputErrorException {
        final var inventoryStatus = getInventoryStatus(storeId, id);

        final var itemOptional = serialValue != null ?
            inventoryStatusItemRepository.findFirstByInventoryStatusAndItemNumberAndSerialValue(inventoryStatus, itemNumber, serialValue)
            : inventoryStatusItemRepository.findByInventoryStatusAndItemNumber(inventoryStatus, itemNumber);

        if (itemOptional.isEmpty()) {
            throw new InputErrorException(ITEM_NOT_PART_OF_STATUS_ERROR);
        }

        var item = itemOptional.get();

        item.setCountedQuantity(0);
        item.setAdjustedQuantity(0);
        item.setCostDifference(BigDecimal.ZERO);
        item.setAdjustmentStatus(null);

        if (item.isSerialValueAdjusted()) {
            log.info("Reset serialValue to ' ' for item with id {}", item.getId());
            item.setSerialValueAdjusted(false);
            item.setSerialValue(" ");
        }

        inventoryStatusItemRepository.save(item);

        final var updatedDetails = inventoryStatusItemRepository.getItem(item.getId());

        return InventoryStatusItemCountChangeResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Counted quantity reset to 0")
            .itemDetails(updatedDetails)
            .build();
    }

    public InventoryStatusItemCountChangeResponse addUnexpectedSerialItem(@NotNull final Integer storeId,
                                                                          @NotNull final Long id,
                                                                          @NotNull final String itemNumber,
                                                                          @NotNull final String serialValue,
                                                                          final StatusType status,
                                                                          final String comment,
                                                                          final boolean triggerNotifications) throws InputErrorException, InternalErrorException {

        final var inventoryStatus = getInventoryStatus(storeId, id);

        final var existingItem = inventoryStatusItemRepository.findFirstByInventoryStatusAndSerialValue(inventoryStatus, serialValue);

        if (existingItem.isPresent() && existingItem.get().getAdjustedQuantity() > 0) {
            throw new InputErrorException("Item is already part of this inventory and adjusted");
        }

        final var itemDetail = storeItemService.itemDetailsBuilder(itemNumber);
        if (itemDetail.getItemSerialType() == ItemDetailType.NONE) {
            throw new InputErrorException("Item is not serialized");
        }

        if (itemDetail.getItemSerialType() == ItemDetailType.IMEI && !SerialDetailUtils.isValidImei(serialValue)) {
            throw new InputErrorException("IMEI is not valid");
        }

        final var categoryFromProductType = InventoryItemCategory.fromItemDetails(itemDetail.getDescription(), itemDetail.getProductType());

        var inventoryItem = existingItem.orElseGet(() -> InventoryStatusItem.builder()
            .inventoryStatus(inventoryStatus)
            .itemNumber(itemNumber)
            .quantity(0)
            .adjustedQuantity(0)
            .costDifference(BigDecimal.ZERO)
            .serialType(itemDetail.getItemSerialType())
            .category(categoryFromProductType)
            .serialValue(serialValue)
            .build());

        inventoryItem.setCountedQuantity(1);

        if (status != null) {
            inventoryItem.setAdjustedQuantity(1);
            inventoryItem.setAdjustmentStatus(status);
            inventoryItem.setCostDifference(itemDetail.getCostPrice());
            inventoryItem.setComment(comment);
        }

        inventoryStatusItemRepository.save(inventoryItem);

        if (triggerNotifications) {
            notifyFrontend(storeId, inventoryStatus);
        }

        return InventoryStatusItemCountChangeResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Item added to inventory status")
            .itemDetails(inventoryStatusItemRepository.getItem(inventoryItem.getId()))
            .build();
    }

    public InventoryStatusItemCountChangeResponse confirmCountedQuantity(@NotNull final Integer storeId,
                                                                         @NotNull final Long id,
                                                                         @NotNull final String itemNumber,
                                                                         @NotNull final Integer quantity,
                                                                         @NotNull StatusType status,
                                                                         String comment,
                                                                         final boolean triggerNotifications) throws InputErrorException, InternalErrorException {
        final var inventoryStatus = getInventoryStatus(storeId, id);

        final var itemOptional = inventoryStatusItemRepository.findByInventoryStatusAndItemNumber(inventoryStatus, itemNumber);
        if (itemOptional.isEmpty()) {
            throw new InputErrorException(ITEM_NOT_PART_OF_STATUS_ERROR);
        }

        var item = itemOptional.get();

        if (item.getSerialType() != ItemDetailType.NONE) {
            throw new InputErrorException("itemNumber is serialized and quantity cannot be changed");
        }

        if (quantity <= item.getQuantity()) {
            throw new InputErrorException("quantity cannot be less than expected quantity");
        }

        if (item.getAdjustedQuantity() > 0) {
            throw new InputErrorException("This item has already been adjusted");
        }

        final var itemDetail = storeItemService.itemDetailsBuilder(item.getItemNumber());

        var adjustedQuantity = quantity - item.getQuantity();
        item.setCountedQuantity(quantity);
        item.setAdjustedQuantity(adjustedQuantity);
        item.setCostDifference(itemDetail.getCostPrice().multiply(BigDecimal.valueOf(adjustedQuantity)));
        item.setAdjustmentStatus(status);
        item.setComment(comment);
        inventoryStatusItemRepository.save(item);

        if (triggerNotifications) {
            notifyFrontend(storeId, inventoryStatus);
        }

        return InventoryStatusItemCountChangeResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Counted quantity confirmed to " + quantity)
            .itemDetails(inventoryStatusItemRepository.getItem(item.getId()))
            .build();
    }

    public InventoryStatusItemCountChangeResponse removeMissingItem(@NotNull final Integer storeId,
                                                                    @NotNull final Long id,
                                                                    @NotNull final Long inventoryStatusItemId,
                                                                    @NotNull final StatusType reason,
                                                                    final String comment,
                                                                    final StatusType fromStatus,
                                                                    final Integer quantity,
                                                                    final boolean triggerNotifications) throws InputErrorException {

        final var inventoryStatus = getInventoryStatus(storeId, id);

        if (!StatusType.REMOVE_STATUSES.contains(reason) && reason != StatusType.VISITATION) {
            throw new InputErrorException("Invalid reason for removing item");
        }

        final var inventoryStatusItemOptional = inventoryStatusItemRepository.findById(inventoryStatusItemId);
        if (inventoryStatusItemOptional.isEmpty() || !inventoryStatusItemOptional.get().getInventoryStatus().getId().equals(id)) {
            throw new InputErrorException("inventoryStatusItemId is not found or part of this inventory");
        }

        final var inventoryStatusItem = inventoryStatusItemOptional.get();

        if (inventoryStatusItem.getSerialType() == ItemDetailType.NONE && (fromStatus == null || quantity == null || quantity <= 0)) {
            throw new InputErrorException("quantity and fromStatus must be specified for non-serialized items");
        }

        if (inventoryStatusItem.getSerialType() != ItemDetailType.NONE) {
            removeSerializedItem(storeId, reason, comment, inventoryStatusItem);
        } else {
            removeNonSerializedItem(storeId, reason, comment, inventoryStatusItem, fromStatus, quantity);
        }

        if (triggerNotifications) {
            notifyFrontend(storeId, inventoryStatus);
        }

        return InventoryStatusItemCountChangeResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Changed status of item to " + reason)
            .itemDetails(inventoryStatusItemRepository.getItem(inventoryStatusItem.getId()))
            .build();
    }

    private void removeNonSerializedItem(final Integer storeId,
                                         final StatusType reason,
                                         final String comment,
                                         final InventoryStatusItem inventoryStatusItem,
                                         final StatusType fromStatus,
                                         final Integer quantity) throws InputErrorException {

        final var stockItems = stockItemRepository.findAllByStoreIdAndItemNumberIn(storeId, List.of(inventoryStatusItem.getItemNumber()), fromStatus);

        if (stockItems.isEmpty() || stockItems.size() < quantity) {
            throw new InputErrorException("No stock items found matching itemNumber, status and quantity. " + stockItems.size() + " found.");
        }

        BigDecimal costDifference = BigDecimal.ZERO;

        for (var stockItem : stockItems.subList(0, quantity)) {
            costDifference = costDifference.add(stockItem.getCurrentValue());
        }

        inventoryStatusItem.setCostDifference(costDifference.multiply(BigDecimal.valueOf(-1)));
        inventoryStatusItem.setAdjustedFromStatus(fromStatus);
        inventoryStatusItem.setAdjustmentStatus(reason);
        inventoryStatusItem.setAdjustedQuantity(quantity);
        inventoryStatusItem.setComment(comment);
        inventoryStatusItem.setCountedQuantity(inventoryStatusItem.getQuantity() - quantity);
        inventoryStatusItemRepository.saveAndFlush(inventoryStatusItem);
    }

    private void setStockItemAsRemoved(final Long inventoryStatusId,
                                       final StatusType reason,
                                       final String comment,
                                       final StockItem stockItem) throws InternalErrorException {

        ItemEventType event;
        if (StatusType.REMOVE_STATUSES.contains(reason)) {
            stockItem.setRemoved(LocalDateTime.now());
            event = ItemEventType.INVENTORY_COUNT_ITEM_REMOVED;
        } else {
            event = ItemEventType.ITEM_MOVED_TO_VISITATION;
        }

        final var stockItemEvent = StockItemEvent.builder()
            .stockItem(stockItem)
            .storeId(stockItem.getStoreId())
            .event(event)
            .key(ItemEventKeyType.INVENTORY_COUNT_ID)
            .value(inventoryStatusId.toString())
            .secondaryKey(ItemEventKeyType.COMMENT)
            .secondaryValue(comment)
            .build();

        stockItem.getItemEvents().add(stockItemEvent);

        final var fromStatus = stockItem.getStatus();

        stockItemService.updateStatus(stockItem, reason);

        stockItemService.itemRemovedFromSellableStock(stockItem, fromStatus, event);
        accountingEventService.handleItemRemove(stockItem, event);
    }

    private void removeSerializedItem(final Integer storeId,
                                      final StatusType reason,
                                      final String comment,
                                      final InventoryStatusItem inventoryStatusItem) throws InputErrorException {

        // If serialValueAdjusted is set, then we are in migration scenario and have to look after serial value
        // of " " even if the value has been changed during status.
        final var serialValue = !inventoryStatusItem.isSerialValueAdjusted() ? inventoryStatusItem.getSerialValue() : " ";

        final var stockItem = stockItemService.findStockItemByDetails(storeId, inventoryStatusItem.getItemNumber(), serialValue);

        if (stockItem == null) {
            throw new InputErrorException("Stock item not found matching serialNumber and storeId");
        }

        inventoryStatusItem.setCostDifference(stockItem.getCurrentValue().multiply(BigDecimal.valueOf(-1)));
        inventoryStatusItem.setAdjustedFromStatus(stockItem.getStatus());
        inventoryStatusItem.setAdjustmentStatus(reason);
        inventoryStatusItem.setAdjustedQuantity(1);
        inventoryStatusItem.setComment(comment);
        inventoryStatusItemRepository.saveAndFlush(inventoryStatusItem);
    }

    private InventoryScanResponse buildInputError(StatusScanResult scanResult, Integer storeId, Long id, InventoryItemDetails itemDetails, String message) throws InputErrorException {
        return InventoryScanResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.INPUT_ERROR)
            .scanResult(scanResult)
            .message(message)
            .itemDetails(itemDetails)
            .inventoryStatusSummary(getInventoryStatusSummary(storeId, id))
            .build();
    }

    @Transactional
    public ConfigureInventoryStatusResponse addItemGroupToPartialStatus(@NotNull final Integer storeId,
                                                                        @NotNull final Long id,
                                                                        @NotEmpty final String itemGroup) throws InputErrorException {

        final var inventoryStatus = getInventoryStatus(storeId, id);

        if (!itemGroupRepository.existsById(itemGroup)) {
            throw new InputErrorException("Item group " + itemGroup + " does not exist");
        }

        if (inventoryStatus.getStatusType() == InventoryStatusType.FULL) {
            throw new InputErrorException("Items and item groups cannot be added to FULL inventory status");
        }

        if (!inventoryStatus.getItemGroups().contains(itemGroup)) {
            inventoryStatus.getItemGroups().add(itemGroup);
            inventoryStatusRepository.save(inventoryStatus);
        }

        return getResponse(storeId, inventoryStatus, "Item group added to inventory status");
    }

    @Transactional
    public ConfigureInventoryStatusResponse deleteItemGroupFromPartialStatus(final Integer storeId,
                                                                             final Long id,
                                                                             final String itemGroup) throws InputErrorException {
        final var inventoryStatus = getInventoryStatus(storeId, id);

        if (inventoryStatus.getStatusType() == InventoryStatusType.FULL) {
            throw new InputErrorException("Items and item groups cannot be removed from FULL inventory status");
        }

        if (inventoryStatus.getItemGroups().contains(itemGroup)) {
            inventoryStatus.getItemGroups().remove(itemGroup);
            inventoryStatusRepository.saveAndFlush(inventoryStatus);
        }

        return getResponse(storeId, inventoryStatus, "Item group removed from inventory status");
    }

    @Transactional
    public ConfigureInventoryStatusResponse addItemNumberToPartialStatus(@NotNull final Integer storeId,
                                                                         @NotNull final Long id,
                                                                         @NotEmpty final String itemNumber) throws InputErrorException {

        final var inventoryStatus = getInventoryStatus(storeId, id);

        if (!itemDetailsRepository.existsById(itemNumber)) {
            throw new InputErrorException("Item number " + itemNumber + " does not exist");
        }

        if (inventoryStatus.getStatusType() == InventoryStatusType.FULL) {
            throw new InputErrorException("Items and item groups cannot be added to FULL inventory status");
        }

        if (!inventoryStatus.getItemNumbers().contains(itemNumber)) {
            inventoryStatus.getItemNumbers().add(itemNumber);
            inventoryStatusRepository.save(inventoryStatus);
        }

        return getResponse(storeId, inventoryStatus, "Item number added to inventory status");
    }

    @Transactional
    public ConfigureInventoryStatusResponse deleteItemNumberFromPartialStatus(final Integer storeId,
                                                                              final Long id,
                                                                              final String itemNumber) throws InputErrorException {
        final var inventoryStatus = getInventoryStatus(storeId, id);

        if (inventoryStatus.getStatusType() == InventoryStatusType.FULL) {
            throw new InputErrorException("Items and item groups cannot be removed from FULL inventory status");
        }

        if (inventoryStatus.getItemNumbers().contains(itemNumber)) {
            inventoryStatus.getItemNumbers().remove(itemNumber);
            inventoryStatusRepository.save(inventoryStatus);
        }

        return getResponse(storeId, inventoryStatus, "Item number removed from inventory status");
    }

    public ConfigureInventoryStatusResponse joinInventoryStatus(final Integer storeId, final Long id) throws InputErrorException {
        final var inventoryStatus = getInventoryStatus(storeId, id);

        final var emailAddress = authenticationService.getLoggedInEmail() != null
            ? authenticationService.getLoggedInEmail() : authenticationService.getLoggedInUsername();

        if (!inventoryStatus.getUsers().contains(emailAddress)) {
            inventoryStatus.getUsers().add(emailAddress);
            inventoryStatusRepository.save(inventoryStatus);
        }

        notifyFrontend(storeId, inventoryStatus);

        return getResponse(storeId, inventoryStatus, "Username " + emailAddress + " joined inventory status");
    }

    public ConfigureInventoryStatusResponse beginInventoryStatus(final Integer storeId, final Long id) throws InputErrorException {
        final var inventoryStatus = getInventoryStatus(storeId, id);

        if (inventoryStatus.getStatus() == Status.CREATED) {
            inventoryStatus.setStatus(Status.IN_PROGRESS);
            inventoryStatusRepository.save(inventoryStatus);

            notifyFrontend(storeId, inventoryStatus);

            return getResponse(storeId, inventoryStatus, "Inventory status started");
        }

        throw new InputErrorException("Inventory status is not in CREATED status");
    }

    public ConfigureInventoryStatusResponse savePartialInventoryStatus(final @NotNull Integer storeId, @NotNull final Long id) throws InputErrorException {
        final var inventoryStatus = getInventoryStatus(storeId, id);

        if (inventoryStatus.getStatusType() == InventoryStatusType.FULL) {
            throw new InputErrorException("Only partial inventory statuses can be created by this method");
        }

        if (inventoryStatus.getStatus() != Status.CREATING) {
            throw new InputErrorException("Current status must be CREATING to save partial inventory status");
        }

        asyncInventoryStatusService.addItemsForPartialStatus(inventoryStatus);
        return getResponse(storeId, inventoryStatus, "Creating partial inventory status");
    }

    public InventoryStatusResponse completeInventoryStatus(final Integer storeId, final Long id, final CompleteInventoryStatusRequest notes) throws InputErrorException, InternalErrorException {
        final var summary = getInventoryStatusSummary(storeId, id);

        validateIfCompleteStatusIsAllowed(summary);

        final var inventoryStatus = inventoryStatusRepository.findById(id).orElseThrow();
        inventoryStatus.setStatus(Status.COMPLETED);
        inventoryStatus.setNotes(notes.getNotes());
        inventoryStatusRepository.save(inventoryStatus);

        final var serialAdjustedItems = inventoryStatusItemRepository.findAllSerialAdjustedItems(id);
        for (InventoryStatusItem serialAdjustedItem : serialAdjustedItems) {
            log.info("Serial adjusted item: {}, update stock", serialAdjustedItem);
            final var stockItemOptional = stockItemRepository.getStockItemByItemNumberAndStoreIdAndDetailValue(serialAdjustedItem.getItemNumber(), storeId, " ");
            if (!stockItemOptional.isEmpty()) {
                final var stockItem = stockItemOptional.getFirst();
                final var serialValue = serialAdjustedItem.getSerialValue();
                log.info("Found stock item with itemNumber {} having serialValue ' ' and id {}, giving serialValue {}", serialAdjustedItem.getItemNumber(), stockItem.getId(), serialValue);
                stockItem.getItemDetails().getFirst().setValue(serialValue);
                stockItemRepository.save(stockItem);
            } else {
                final var stockItemWithoutDetails = stockItemRepository.getStockItemByItemNumberAndStoreIdAndNoItemDetails(serialAdjustedItem.getItemNumber(), storeId);
                if (!stockItemWithoutDetails.isEmpty()) {
                    final var stockItem = stockItemWithoutDetails.getFirst();
                    final var serialValue = serialAdjustedItem.getSerialValue();
                    final var serialType = serialAdjustedItem.getSerialType();
                    log.info("Found stock item with itemNumber {} and id {}, adding serialValue {} with type {}", serialAdjustedItem.getItemNumber(), stockItem.getId(), serialValue, serialType);

                    stockItem.getItemDetails().add(StockItemDetail.builder()
                        .stockItem(stockItem)
                        .detail(serialType)
                        .value(serialValue)
                        .build());

                    stockItemRepository.save(stockItem);
                } else {
                    log.error("No stock item found with itemNumber {} and serialValue ' '", serialAdjustedItem.getItemNumber());
                }
            }
        }

        final var adjustedInventoryStatusItems = inventoryStatusItemRepository.findAllAdjustedItems(id);
        for (final var inventoryStatusItem : adjustedInventoryStatusItems) {

            final var adjustmentStatus = inventoryStatusItem.getAdjustmentStatus();
            final var itemDetail = storeItemService.itemDetailsBuilder(inventoryStatusItem.getItemNumber());

            if (inventoryStatusItem.getSerialType() == null || inventoryStatusItem.getSerialType() == ItemDetailType.NONE) {
                if (StatusType.REMOVE_STATUSES.contains(inventoryStatusItem.getAdjustmentStatus())) {
                    completeRemoveNonSerialItemsFromStatus(storeId, id, inventoryStatusItem);
                } else {
                    completeAddNonSerialItemsFromStatus(storeId, id, inventoryStatusItem, itemDetail, adjustmentStatus);
                }
            } else if (inventoryStatusItem.getSerialValue() != null && inventoryStatusItem.getAdjustedQuantity() == 1) {
                if (StatusType.REMOVE_STATUSES.contains(inventoryStatusItem.getAdjustmentStatus())) {
                    completeRemoveSerialItemFromStatus(id, storeId, inventoryStatusItem);
                } else {
                    completeAddSerialItemFromStatus(storeId, id, inventoryStatusItem, itemDetail, adjustmentStatus);
                }
            }
        }

        notifyFrontend(storeId, inventoryStatus);

        return InventoryStatusResponse.builder()
            .message("Inventory status completed")
            .result(Result.SUCCESS)
            .trackingId(getTrackingId())
            .build();
    }

    private static void validateIfCompleteStatusIsAllowed(InventoryStatusSummary summary) throws InputErrorException {
        if (summary.getStatus() != Status.IN_PROGRESS) {
            throw new InputErrorException("Inventory status can only be completed when in progress");
        }

        if (summary.getTotalMissingItems() > 0) {
            throw new InputErrorException("Inventory status cannot be completed when there are missing items");
        }

        if (summary.getTotalUnexpectedItems() > 0) {
            throw new InputErrorException("Inventory status cannot be completed when there are unexpected items");
        }
    }

    private void completeRemoveSerialItemFromStatus(final Long id, final Integer storeId, final InventoryStatusItem inventoryStatusItem) throws InternalErrorException {
        log.info("Removing stock item for item number {} because of negative adjustment. From status: {}", inventoryStatusItem.getItemNumber(), inventoryStatusItem.getAdjustedFromStatus());

        final var serialValue = inventoryStatusItem.getSerialValue();
        final var stockItem = stockItemService.findStockItemByDetails(storeId, inventoryStatusItem.getItemNumber(), serialValue);

        setStockItemAsRemoved(id, inventoryStatusItem.getAdjustmentStatus(), inventoryStatusItem.getComment(), stockItem);
    }

    private void completeAddSerialItemFromStatus(Integer storeId, Long id, InventoryStatusItem inventoryStatusItem, ItemDetails itemDetail, StatusType adjustmentStatus) throws InternalErrorException {
        log.info("Creating stock item for item number {} with cost price {}", inventoryStatusItem.getItemNumber(), itemDetail.getCostPrice());

        var stockItem = stockItemService.findStockItemBySerialDetails(List.of(SerialDetail.builder()
            .type(inventoryStatusItem.getSerialType())
            .value(inventoryStatusItem.getSerialValue())
            .build()));

        StatusType oldStatus = null;
        boolean newItem = false;
        if (stockItem != null) {
            oldStatus = stockItem.getStatus();
            log.info("Item already in the database: {}, setting status to {} and store to {}", stockItem, adjustmentStatus, storeId);
        } else {
            newItem = true;
            log.info("Creating new item in the database: {}, setting status to {} and store to {}", itemDetail.getItemNumber(), adjustmentStatus, storeId);
            stockItem = stockItemService.createStockItem(itemDetail.getItemNumber(), storeId, itemDetail.getCostPrice());
            stockItem.getItemDetails().add(StockItemDetail.builder()
                .stockItem(stockItem)
                .detail(inventoryStatusItem.getSerialType())
                .value(inventoryStatusItem.getSerialValue())
                .build());
        }
        stockItemService.updateStatus(stockItem, adjustmentStatus);
        stockItem.setStoreId(storeId);
        final var stockItemEvent = StockItemEvent.builder()
            .stockItem(stockItem)
            .storeId(stockItem.getStoreId())
            .event(ItemEventType.INVENTORY_COUNT_ITEM_ADDED)
            .key(ItemEventKeyType.INVENTORY_COUNT_ID)
            .value(id.toString())
            .secondaryKey(ItemEventKeyType.COMMENT)
            .secondaryValue(inventoryStatusItem.getComment())
            .build();
        stockItem.getItemEvents().add(stockItemEvent);
        stockItemRepository.save(stockItem);
        if (newItem) {
            stockItemService.itemAdded(stockItem, ItemEventType.INVENTORY_COUNT_ITEM_ADDED);
        } else {
            accountingEventService.handleItemStatusChange(stockItem, oldStatus, adjustmentStatus, ItemEventType.INVENTORY_COUNT_ITEM_ADDED, null);
        }
    }

    private void completeRemoveNonSerialItemsFromStatus(Integer storeId, Long id, InventoryStatusItem inventoryStatusItem) throws InputErrorException, InternalErrorException {
        log.info("Removing {} stock items for item number {} because of negative adjustment. From status: {}", inventoryStatusItem.getAdjustedQuantity(), inventoryStatusItem.getItemNumber(), inventoryStatusItem.getAdjustedFromStatus());

        final var stockItems = stockItemRepository.findAllByStoreIdAndItemNumberIn(storeId, List.of(inventoryStatusItem.getItemNumber()), inventoryStatusItem.getAdjustedFromStatus());

        if (stockItems.isEmpty() || stockItems.size() < inventoryStatusItem.getAdjustedQuantity()) {
            throw new InputErrorException("No stock items found matching itemNumber, status and quantity. " + stockItems.size() + " found.");
        }

        BigDecimal costDifference = BigDecimal.ZERO;

        final var itemsToRemove = stockItems.subList(0, inventoryStatusItem.getAdjustedQuantity());
        log.info("Found {} items with fromStatus {}, removing {} of them", stockItems.size(), inventoryStatusItem.getAdjustedFromStatus(), itemsToRemove.size());

        for (var stockItem : itemsToRemove) {
            setStockItemAsRemoved(id, inventoryStatusItem.getAdjustmentStatus(), inventoryStatusItem.getComment(), stockItem);

            costDifference = costDifference.add(stockItem.getCurrentValue());
        }
    }

    private void completeAddNonSerialItemsFromStatus(Integer storeId, Long id, InventoryStatusItem inventoryStatusItem, ItemDetails itemDetail, StatusType adjustmentStatus) throws InternalErrorException {
        log.info("Creating {} stock items for item number {} because of positive adjustment", inventoryStatusItem.getAdjustedQuantity(), inventoryStatusItem.getItemNumber());

        final var stockItemsToSave = new ArrayList<StockItem>();
        for (var i = 0; i < inventoryStatusItem.getAdjustedQuantity(); i++) {

            log.info("Creating stock item for item number {} with cost price {}", inventoryStatusItem.getItemNumber(), itemDetail.getCostPrice());

            final var stockItem = stockItemService.createStockItem(inventoryStatusItem.getItemNumber(), storeId, itemDetail.getCostPrice());
            stockItemService.updateStatus(stockItem, adjustmentStatus);

            final var stockItemEvent = StockItemEvent.builder()
                .stockItem(stockItem)
                .storeId(stockItem.getStoreId())
                .event(ItemEventType.INVENTORY_COUNT_ITEM_ADDED)
                .key(ItemEventKeyType.INVENTORY_COUNT_ID)
                .value(id.toString())
                .secondaryKey(ItemEventKeyType.COMMENT)
                .secondaryValue(inventoryStatusItem.getComment())
                .build();
            stockItem.getItemEvents().add(stockItemEvent);

            stockItemsToSave.add(stockItem);
        }

        stockItemService.itemsAdded(stockItemsToSave, ItemEventType.INVENTORY_COUNT_ITEM_ADDED);
    }

    public InventoryStatusResponse deleteInventoryStatus(final Integer storeId, final Long id) throws InputErrorException {
        final var inventoryStatus = getInventoryStatus(storeId, id);

        if (inventoryStatus.getStatus() == Status.COMPLETED) {
            throw new InputErrorException("Inventory status cannot be deleted when it is completed");
        }

        inventoryStatusRepository.delete(inventoryStatus);

        notifyFrontend(storeId, inventoryStatus);

        return InventoryStatusResponse.builder()
            .trackingId(getTrackingId())
            .message("Inventory status deleted")
            .result(Result.SUCCESS)
            .build();
    }

    private ConfigureInventoryStatusResponse getResponse(Integer storeId, InventoryStatus inventoryStatus, String message) {
        return ConfigureInventoryStatusResponse.builder()
            .trackingId(getTrackingId())
            .message(message)
            .result(Result.SUCCESS)
            .inventoryStatus(inventoryStatus)
            .itemGroups(inventoryStatus.getItemGroups() != null ? itemGroupRepository.getItemGroupCount(storeId, inventoryStatus.getItemGroups()) : Collections.emptyList())
            .itemNumbers(inventoryStatusRepository.getItemNumberCount(inventoryStatus.getItemNumbers(), storeId, StatusType.INCLUDE_IN_STATUS))
            .scannerUsers(inventoryStatus.getUsers())
            .build();
    }

    private InventoryStatus getInventoryStatus(final Integer storeId, final Long id) throws InputErrorException {
        final var inventoryStatus = inventoryStatusRepository.findById(id);
        if (inventoryStatus.isEmpty()) {
            throw new InputErrorException("Inventory status with id " + id + " not found");
        }

        if (!storeId.equals(inventoryStatus.get().getStoreId())) {
            throw new InputErrorException("Inventory status with id " + id + " does not match storeId " + storeId);
        }

        return inventoryStatus.get();
    }

    public ListInventoryStatusResponse listInventoryStatus(final Integer storeId,
                                                           final InventoryStatusType statusType,
                                                           final Status status,
                                                           final LocalDate fromDate,
                                                           final LocalDate toDate,
                                                           final PageRequest pageRequest) {

        var searchResult = inventoryStatusRepository.getInventoryStatusHistory(storeId, status, statusType, fromDate, toDate, pageRequest);

        var inventoryStatusList = searchResult.getContent()
            .stream()
            .map(inventoryStatus -> {
                final var totalCountedQuantity = inventoryStatusRepository.getTotalCountedQuantity(inventoryStatus);
                final var totalCostDifference = inventoryStatusRepository.getTotalCostDifference(inventoryStatus);
                return InventoryStatusListItem.builder()
                    .id(inventoryStatus.getId())
                    .storeId(inventoryStatus.getStoreId())
                    .status(inventoryStatus.getStatus())
                    .statusType(inventoryStatus.getStatusType())
                    .createdAt(inventoryStatus.getCreatedAt().toLocalDate())
                    .createdBy(inventoryStatus.getCreatedBy())
                    .costDifference(totalCostDifference == null ? BigDecimal.ZERO : totalCostDifference)
                    .countedItems(totalCountedQuantity == null ? 0 : totalCountedQuantity)
                    .build();
            }).toList();

        return ListInventoryStatusResponse.builder()
            .result(Result.SUCCESS)
            .message("Returning inventory status")
            .inventoryStatuses(inventoryStatusList)
            .pageNumber(searchResult.getNumber())
            .totalNumberOfPages(searchResult.getTotalPages())
            .totalNumberOfItems(searchResult.getNumberOfElements())
            .pageSize(searchResult.getSize())
            .trackingId(getTrackingId())
            .build();
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }

}
