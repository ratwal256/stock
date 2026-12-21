package dk.nuuday.smrbo.stock.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import dk.nuuday.smrbo.model.iris.IrisItem;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.EanOverride;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.event.MissingEventIdList;
import dk.nuuday.smrbo.stock.model.event.MissingStockItemEvent;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemDetailsResponse;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.ItemEventTypeWithCondition;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.returns.Item;
import dk.nuuday.smrbo.stock.model.returns.ItemReturnEnums;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsRequest;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.repositories.EanOverrideRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemDetailRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemEventRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.facade.IrisServiceFacade;
import dk.nuuday.smrbo.stock.services.facade.MissingEventServiceFacade;
import dk.nuuday.smrbo.stock.utils.SerialDetailUtils;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static dk.nuuday.smrbo.stock.model.StatusType.*;


@Component
@RequiredArgsConstructor
@Slf4j
public class StockItemService {
    private final StockItemRepository stockItemRepository;
    private final StockItemEventRepository stockItemEventRepository;
    private final StockItemDetailRepository stockItemDetailRepository;
    private final StoreItemValueService storeItemValueService;
    private final AccountingEventService accountingEventService;
    private final Tracer tracer;
    private final StoreItemService storeItemService;
    private final EanOverrideRepository eanOverrideRepository;
    private final IrisServiceFacade irisServiceFacade;
    private final MissingEventServiceFacade missingEventServiceFacade;

    public StockItem createStockItem(final String itemNumber, final Integer storeId, final BigDecimal irisItemCost) {

        final var itemCost = irisItemCost != null ? irisItemCost : BigDecimal.ZERO;

        return StockItem.builder()
            .itemNumber(itemNumber)
            .storeId(storeId)
            .createdAt(LocalDateTime.now())
            .added(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .currentValue(itemCost)
            .costPrice(itemCost)
            .location(LocationType.IN_STORE)
            .status(StatusType.SELLABLE)
            .financialCurrentValue(itemCost)
            .build();
    }

    public StockItem createStockItem(final String itemNumber, final Integer storeId, final BigDecimal irisItemCost, final StatusType statusType) {
        StockItem stockItem = createStockItem(itemNumber, storeId, irisItemCost);
        if (statusType != null) {
            stockItem.setStatus(statusType);
        }
        return stockItem;
    }


    public void createStockItemDetail(final StockItem stockItem, final SerialDetail serialDetail) {
        var stockItemDetail = StockItemDetail.builder()
            .detail(serialDetail.getType())
            .value(serialDetail.getValue())
            .updatedAt(LocalDateTime.now())
            .stockItem(stockItem)
            .build();
        stockItem.getItemDetails().add(stockItemDetail);
    }

    public void createStockItemEvents(final StockItem stockItem, final String reference, ItemEventType itemEventType) {
        createStockItemEvents(stockItem, ItemEventKeyType.ORDER_ID, reference, itemEventType);
    }

    public void createStockItemEvents(final StockItem stockItem, final ItemEventKeyType itemEventKeyType, final String reference, ItemEventType itemEventType) {
        final var stockItemEvent = StockItemEvent.builder()
            .stockItem(stockItem)
            .storeId(stockItem.getStoreId())
            .event(itemEventType)
            .key(itemEventKeyType)
            .value(reference)
            .build();
        stockItem.getItemEvents().add(stockItemEvent);
    }

    // This methode  createStockItemEvents when item is HANDED_TO_CUSTOMER
    public void createStockItemEvents(final StockItem stockItem, final String rootReference,final String quoteNumber ,final ItemEventType itemEventType, final String reference) {

        final var stockItemEvent = StockItemEvent.builder()
            .stockItem(stockItem)
            .storeId(stockItem.getStoreId())
            .event(itemEventType)
            .key(ItemEventKeyType.QUOTE_NUMBER)
            .value(quoteNumber)
            .secondaryKey(ItemEventKeyType.ORDER_ID)
            .secondaryValue(rootReference)
            .tertiaryKey(ItemEventKeyType.ITEM_REF)
            .tertiaryValue(reference)
            .build();
        stockItem.getItemEvents().add(stockItemEvent);
    }
    public void createStockItemEvents(final StockItem stockItem, final ItemEventKeyType itemEventKeyType, final String reference, ItemEventType itemEventType,final ItemEventKeyType secondaryEventKeyType,final String requisition) {
        final var stockItemEvent = StockItemEvent.builder()
            .stockItem(stockItem)
            .storeId(stockItem.getStoreId())
            .event(itemEventType)
            .key(itemEventKeyType)
            .value(reference)
            .secondaryKey(secondaryEventKeyType)
            .secondaryValue(requisition)
            .build();
        stockItem.getItemEvents().add(stockItemEvent);
    }
    public void createReturnStockItemEvents(final StockItem stockItem, final ReturnItemsRequest returnItemsRequest, final Item returnItem) {
        final ItemEventType event = returnItemsRequest.getEquipmentType() == ItemReturnEnums.ReturnEquipmentType.OWNED
            ? ItemEventType.OWNED_ITEM_RETURNED_BY_CUSTOMER
            : ItemEventType.RENTED_ITEM_RETURNED_BY_CUSTOMER;

        String reason = null;

        if (returnItemsRequest.getReturnReason() != null) {
            reason = returnItemsRequest.getReturnReason().toString();
        } else if (returnItemsRequest.getItems() != null && !returnItemsRequest.getItems().isEmpty()) {
            reason = returnItemsRequest.getItems().get(0).getReturnReason() != null ?
                returnItemsRequest.getItems().get(0).getReturnReason().toString() : null;
        }

        final String reference = returnItemsRequest.getReference() != null ? returnItemsRequest.getReference() : returnItemsRequest.getItems().get(0).getReference();

        final StockItemEvent stockItemEvent = StockItemEvent.builder()
            .stockItem(stockItem)
            .storeId(stockItem.getStoreId())
            .event(event)
            .key(ItemEventKeyType.TICKET_ID)
            .value(reference)
            .secondaryKey(ItemEventKeyType.REASON)
            .secondaryValue(reason)
            .tertiaryKey(ItemEventKeyType.ITEM_REF)
            .tertiaryValue(returnItem.getReference())
            .build();
        stockItem.getItemEvents().add(stockItemEvent);
    }

    public void createVisitationStockItemEvent(final StockItem stockItem, ItemEventKeyType key, String value) {
        final var stockItemEvent = StockItemEvent.builder()
            .stockItem(stockItem)
            .storeId(stockItem.getStoreId())
            .event(ItemEventType.ITEM_MOVED_TO_VISITATION)
            .key(key)
            .value(value)
            .build();
        stockItem.getItemEvents().add(stockItemEvent);
    }

    public StockItem findStockItemBySerialDetails(final List<SerialDetail> serialDetails) {
        log.info("findStockItemDetail {}", serialDetails);
        var deviceTypes = serialDetails.stream().map(SerialDetail::getType).toList();
        var deviceValues = serialDetails.stream().map(SerialDetail::getValue).toList();
        var stockItemDetails = stockItemDetailRepository.getStockItemDetailsByDetailInAndValueIn(deviceTypes, deviceValues);
        var stockItemDetail = stockItemDetails.stream().findFirst();
        return stockItemDetail.map(StockItemDetail::getStockItem).orElse(null);
    }

    public StockItem findStockItemByDetails(final Integer storeId, final String itemNumber, final String serialValue) {
        var stockItemDetails = stockItemDetailRepository.findStockItemDetailsByItemAndValue(storeId, itemNumber, serialValue);
        var stockItemDetail = stockItemDetails.stream().findFirst();
        return stockItemDetail.map(StockItemDetail::getStockItem).orElse(null);
    }

    public List<StockItem> findStockItemByItemNumber(final String itemNumber, final Integer storeId) {
        log.info("findStockItemDetail {}", itemNumber);
        return stockItemRepository.findAllByStoreIdAndItemNumberIn(storeId, List.of(itemNumber));
    }

    public boolean validateStockItem(final StockItem stockItem, final List<SerialDetail> serialDetails) {
        log.info("validateStockItemDetails {}", serialDetails);
        var stockItemDetails = stockItem.getItemDetails();

        for (SerialDetail serialDetail : serialDetails) {
            if (stockItemDetails.stream().anyMatch(detail ->
                detail.getDetail().equals(serialDetail.getType()) &&
                detail.getValue().equals(serialDetail.getValue()))) {
                log.info("Stock item details {} matches requested details {}", stockItemDetails, serialDetail);
                return true;
            }
        }

        return false;
    }

    public void updateStatus(final StockItem stockItem, final StatusType status) {
        final var fromStatus = stockItem.getStatus();

        if (fromStatus == VISITATION && !(status == SELLABLE || status == IMPERFECT || status == DEMO  || status == PENDING_SHIPMENT)) {
            if(REMOVE_STATUSES.contains(status)){
                stockItem.setRemoved(LocalDateTime.now());
            }
            accountingEventService.handleItemFromVisitation(stockItem);
        }
        else if (REMOVE_STATUSES.contains(status) && !(fromStatus == VISITATION && status == DEMO)) {
            stockItem.setRemoved(LocalDateTime.now());
            stockItem.setFinancialCurrentValue(BigDecimal.ZERO);
        }
        else {
            stockItem.setRemoved(null);
        }
        if(fromStatus == VISITATION && status == DEMO){
            stockItem.setCurrentValue(stockItem.getCostPrice());
            stockItem.setFinancialCurrentValue(stockItem.getCostPrice());
        }
        if (fromStatus != VISITATION && (status == VISITATION || status == DEMO)) {
            log.info("Setting current value to 0 on item id {} since it is moved to VISITATION or DEMO", stockItem.getId());
            stockItem.setCurrentValue(BigDecimal.ZERO);
            stockItem.setFinancialCurrentValue(BigDecimal.ZERO);
        }
        if (fromStatus == VISITATION && (status == SELLABLE || status == IMPERFECT || status == DEMO || status == PENDING_SHIPMENT))  {
            stockItem.setLocation(LocationType.IN_STORE);
        }
        if(fromStatus == DEMO && status == SELLABLE) {
            stockItem.setCurrentValue(stockItem.getCostPrice());
            stockItem.setFinancialCurrentValue(stockItem.getCostPrice());
        }
        if(REMOVE_STATUSES.contains(fromStatus) && status == DEMO){
            stockItem.setCurrentValue(stockItem.getCostPrice());
            stockItem.setFinancialCurrentValue(stockItem.getCostPrice());
        }
        if(fromStatus == DEMO && status == SENT_TO_OTHER_STORE) {
            stockItem.setCurrentValue(stockItem.getCostPrice());
            stockItem.setFinancialCurrentValue(stockItem.getCostPrice());
        }
        stockItem.setStatus(status);
    }

    public List<StockItem> saveStockItemEntity(List<StockItem> stockItems) {
        var dbStockItems = new ArrayList<StockItem>(stockItems.size());
        for (StockItem stockItem : stockItems) {
            var dbStockItem = stockItemRepository.save(stockItem);
            log.info("Stock Item created with StockItem_id, StockItem_ItemNumber- {} {}", dbStockItem.getId(), dbStockItem.getItemNumber());
            dbStockItems.add(dbStockItem);
        }
        return dbStockItems;
    }

    public StockItem saveStockItemEntity(StockItem stockItem) {
        var dbStockItem = stockItemRepository.save(stockItem);
        log.info("StockItem with id {}, itemNumber {}, status {} saved", dbStockItem.getId(), dbStockItem.getItemNumber(), dbStockItem.getStatus());
        return dbStockItem;
    }

    @Transactional
    public void itemAdded(@NotNull final StockItem stockItem, @NotNull final ItemEventType event) throws InternalErrorException {
        itemsAdded(List.of(stockItem), event);
    }

    @Transactional
    public void itemsAdded(@NotNull final List<StockItem> stockItems, @NotNull final ItemEventType event) throws InternalErrorException {
        log.info("{} items added with event {}", stockItems.size(), event);
        if (!stockItems.isEmpty()) {

            for (StockItem stockItem : stockItems) {
                var stockItemEvent = getUnsavedOrLatestEvent(event, stockItem);
                if (stockItemEvent != null) {
                    stockItemEvent.setToStatus(stockItem.getStatus());
                }
            }

            saveStockItemEntity(stockItems);

            updateStoreItemsValues(stockItems, true);

            stockItems.forEach(stockItem -> accountingEventService.handleItemAdd(stockItem, event));
        }
    }

    @Transactional
    public void itemRemovedFromSellableStock(@NotNull final StockItem stockItem,
                                             @NotNull final StatusType fromStatus,
                                             @NotNull final ItemEventType event) throws InternalErrorException {

        updateEventWithFromAndToStatus(fromStatus, stockItem.getStatus(), event, stockItem);
        saveStockItemEntity(stockItem);

        if (isInventoryEmptyForItemInStore(stockItem.getItemNumber(), stockItem.getStoreId())) {
            log.info("Inventory count is 0 for itemNumber {} in storeId {}, updating store item value", stockItem.getItemNumber(), stockItem.getStoreId());
            storeItemValueService.updateStoreItemValue(stockItem.getItemNumber(), stockItem.getStoreId());
        }
    }

    @Transactional
    public void itemsChangedStatus(@NotNull final List<StockItem> stockItems,
                                   @NotNull final StatusType fromStatus,
                                   @NotNull final StatusType toStatus,
                                   @NotNull final ItemEventType event) throws InternalErrorException {

        log.info(">>> itemsChangedStatus: {} items changed status from {} to {} with event {}", stockItems.size(), fromStatus, toStatus, event);

        for (StockItem stockItem : stockItems) {
            updateEventWithFromAndToStatus(fromStatus, toStatus, event, stockItem);
        }

        saveStockItemEntity(stockItems);

        if ((fromStatus == VISITATION || fromStatus == SENT_TO_OTHER_STORE) && toStatus == StatusType.SELLABLE) {
            updateStoreItemsValues(stockItems, true);
        } else if(fromStatus == VISITATION && (toStatus == IMPERFECT || toStatus ==DEMO)){
            updateStoreItemsValues(stockItems, true);
        } else if (!StatusType.INCLUDE_IN_STATUS.contains(toStatus)) {
            updateStoreItemsValues(stockItems, false);
        }

        stockItems.forEach(stockItem -> accountingEventService.handleItemStatusChange(stockItem, fromStatus, toStatus, event, null));
    }

    private static void updateEventWithFromAndToStatus(StatusType fromStatus, StatusType toStatus, ItemEventType event, StockItem stockItem) {
        var stockItemEvent = getUnsavedOrLatestEvent(event, stockItem);

        if (stockItemEvent != null) {
            stockItemEvent.setFromStatus(fromStatus);
            stockItemEvent.setToStatus(toStatus);
        }
    }

    @Nullable
    private static StockItemEvent getUnsavedOrLatestEvent(final ItemEventType event, final StockItem stockItem) {
        var stockItemEvent = stockItem.getItemEvents().stream().filter(itemEvent -> itemEvent.getId() == null)
            .findFirst().orElse(null);

        if (stockItemEvent == null) {
            stockItemEvent = stockItem.getItemEvents().stream()
                .filter(itemEvent -> itemEvent.getEvent() == event)
                .min((o1, o2) -> o2.getId().compareTo(o1.getId()))
                .orElse(null);
        }
        return stockItemEvent;
    }

    private boolean isInventoryEmptyForItemInStore(String itemNumber, Integer storeId) {
        return stockItemRepository.getInventoryCountForByStatusList(itemNumber, storeId, StatusType.INCLUDE_IN_STATUS) == 0;
    }

    private void updateStoreItemsValues(final List<StockItem> stockItems, final boolean isAddOperation) throws InternalErrorException {
        final var itemStorePairs = stockItems.stream()
            .map(item -> Pair.of(item.getItemNumber(), item.getStoreId()))
            .distinct()
            .toList();

        for (var itemNumber : itemStorePairs) {
            if (isAddOperation || isInventoryEmptyForItemInStore(itemNumber.getLeft(), itemNumber.getRight())) {
                log.info("isAddOperation {} or inventory count is 0 for itemNumber {} in storeId {}, updating store item value", isAddOperation, itemNumber.getLeft(), itemNumber.getRight());
                storeItemValueService.updateStoreItemValue(itemNumber.getLeft(), itemNumber.getRight());
            }
        }
    }


    public ItemDetailsResponse getItemLookup(@NotNull final String barcodeString) {
        final String barcode = StringUtils.trimAllWhitespace(barcodeString);
        if (SerialDetailUtils.isValidImei(barcode)) {
            log.info("barcode {} is a valid IMEI number", barcode);

            final List<StockItemDetail> stockItemDetailList = storeItemService.getStockItemDetails(ItemDetailType.IMEI, barcode);

            if (stockItemDetailList.isEmpty()) {
                return ItemDetailsResponse.builder()
                    .trackingId(getTrackingId())
                    .result(Result.SUCCESS)
                    .message("Varen kunne ikke findes. Kontakt Device Management hvis du mener det er en fejl")
                    .build();
            }

            var stockItem = stockItemDetailList.get(0).getStockItem();

            return ItemDetailsResponse.builder()
                .trackingId(getTrackingId())
                .result(Result.SUCCESS)
                .message("Returning item number found")
                .itemNumber(stockItem.getItemNumber())
                .build();
        }
        if(isValidEAN(barcode)) {

            final var itemNumberFromEan = eanOverrideRepository.findByEan(barcode)
                .map(EanOverride::getItemNumber)
                .orElse(irisServiceFacade.getIrisItemByEan(barcode)
                    .map(IrisItem::getItemNumber)
                    .orElse(null));

            if (itemNumberFromEan != null) {
                return ItemDetailsResponse.builder()
                    .trackingId(getTrackingId())
                    .result(Result.SUCCESS)
                    .itemNumber(itemNumberFromEan)
                    .message("Returning item number found")
                    .build();
            }
            else {
                return ItemDetailsResponse.builder()
                    .trackingId(getTrackingId())
                    .result(Result.SUCCESS)
                    .message("Varen kunne ikke findes. Kontakt Device Management hvis du mener det er en fejl")
                    .build();
            }

        }

        if (SerialDetailUtils.isValidMac(barcode)) {
            log.info("Identifier {} is a valid MAC address", barcode);

            final List<StockItemDetail> stockItemDetailList = storeItemService.getStockItemDetails(ItemDetailType.MAC_ADDRESS, barcode);

            if (stockItemDetailList.isEmpty()) {
                return ItemDetailsResponse.builder()
                    .trackingId(getTrackingId())
                    .result(Result.SUCCESS)
                    .message("Varen kunne ikke findes. Kontakt Device Management hvis du mener det er en fejl")
                    .build();
            }

            var stockItem = stockItemDetailList.get(0).getStockItem();

            return ItemDetailsResponse.builder()
                .trackingId(getTrackingId())
                .result(Result.SUCCESS)
                .message("Returning item number found")
                .itemNumber(stockItem.getItemNumber())
                .build();
        }


        log.info("barcode {} is a valid serial number", barcode);
        final List<StockItemDetail> stockItemDetailList = storeItemService.getStockItemDetails(ItemDetailType.SERIALNO, barcode);

        if (stockItemDetailList != null && !stockItemDetailList.isEmpty()) {
            var stockItem = stockItemDetailList.get(0).getStockItem();
            log.info("Serial number detected and found in stock, item number is {}", stockItem.getItemNumber());
            return ItemDetailsResponse.builder()
                .trackingId(getTrackingId())
                .result(Result.SUCCESS)
                .itemNumber(stockItem.getItemNumber())
                .message("Returning item number found")
                .build();
        }

        return ItemDetailsResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.INPUT_ERROR)
            .message("Varen kunne ikke findes. Kontakt Device Management hvis du mener det er en fejl")
            .build();

    }

    public List<String> insertMissingEventToAccount(@NotNull final MissingEventIdList missingEventIdList) throws InternalErrorException, InputErrorException {
        List<StockItemEvent> stockItemEventList = stockItemEventRepository.findByIdIn(missingEventIdList.getMissingEventIds());

        log.info("Got missing events data from Stock event table {}", stockItemEventList);

        List<MissingStockItemEvent>  missingStockItemEvents = stockItemEventList.stream().map(stockItemEvent -> MissingStockItemEvent.builder()
            .stockItemId(stockItemEvent.getStockItem().getId())
            .itemNumber(stockItemEvent.getStockItem().getItemNumber())
            .itemDetailKey(String.valueOf(getstockItemDetail(stockItemEvent.getStockItem().getItemDetails(),stockItemEvent.getStockItem().getId()).getDetail()))
            .itemDetailValue(String.valueOf(getstockItemDetail(stockItemEvent.getStockItem().getItemDetails(),stockItemEvent.getStockItem().getId()).getValue()))
            .eventTime(stockItemEvent.getCreatedAt())
            .eventInitiator(stockItemEvent.getCreatedBy())
            .storeId(Long.valueOf(stockItemEvent.getStoreId()))
            .transactionIdentification(getTransactionIdentification(stockItemEvent.getCreatedAt().toLocalDate()))
            .eventDetailKey1(String.valueOf(stockItemEvent.getKey()))
            .eventDetailValue1(stockItemEvent.getValue())
            .eventDetailKey2(String.valueOf(stockItemEvent.getSecondaryKey()))
            .eventDetailValue2(stockItemEvent.getSecondaryValue())
            .status(String.valueOf(stockItemEvent.getToStatus()))
            .event(String.valueOf(getEventAndFinancialImpactType(stockItemEvent).get("event")))
            .financialImpact(getFinancialImpactValue(getEventAndFinancialImpactType(stockItemEvent).get("isCredit"),stockItemEvent.getStockItem().getCostPrice()))
            .build()).toList();

        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        List<dk.nuuday.smrbo.model.accounting.MissingStockItemEvent> missingStockItemEventList = missingStockItemEvents.stream().map(
            missingStockItemEvent -> objectMapper.convertValue(missingStockItemEvent,dk.nuuday.smrbo.model.accounting.MissingStockItemEvent.class)).toList();

        log.info("For missing events created Stock reporting list {}", missingStockItemEventList);
         if(missingStockItemEventList.isEmpty())
         {
             log.info("Invalid input Missing id's : {}" , missingEventIdList.getMissingEventIds());
             throw new InputErrorException("Invalid input Missing id's :" + missingEventIdList.getMissingEventIds());
         }
        return missingEventServiceFacade.insertMissingEvent(missingStockItemEventList);

    }

    private StockItemDetail getstockItemDetail(List<StockItemDetail> stockItemDetail, Long stockItemId){
        return stockItemDetail.stream().filter(itemDetail -> itemDetail.getStockItem().getId().equals(stockItemId)).findFirst().orElseGet(StockItemDetail::new);
    }

    private String getTransactionIdentification(final LocalDate date) {
        String identificationPrefix = "NS" + (date.getYear() % 100);
        var diff = date.getDayOfYear();
        String str = String.format("%04d", diff);
        return identificationPrefix + str;
    }

    private Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
    {
        ItemEventTypeWithCondition itemEventType = ItemEventTypeWithCondition.valueOf(String.valueOf(stockItemEvent.getEvent()));

        return itemEventType.getEventAndFinancialImpactType(stockItemEvent);
    }

    private BigDecimal getFinancialImpactValue(Object isCredit, BigDecimal costPrice){

        if (isCredit instanceof Boolean) {
            boolean condition = (boolean) isCredit;
            return condition ? costPrice.negate() : costPrice;
        } else {
            return BigDecimal.valueOf(0);
        }
    }

    private boolean isValidEAN(@NotNull String eanString) {
        var ean = eanString.length() == 12 ? "0" + eanString : eanString;

        // Check if the input is a numeric string of length 8, 12, or 13
        if (ean.length() != 13 || !ean.matches("\\d+")) {
            return false;
        }

        // Calculate the checksum digit
        int sum = 0;
        for (int i = 0; i < ean.length() - 1; i++) {
            int digit = Character.getNumericValue(ean.charAt(i));
            sum += (i % 2 == 0) ? digit : digit * 3;
        }
        int checksum = (10 - (sum % 10)) % 10;

        // Compare the calculated checksum with the last digit of the input
        int lastDigit = Character.getNumericValue(ean.charAt(ean.length() - 1));
        return checksum == lastDigit;
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }

}
