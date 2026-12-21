package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.item.UpdateItemRequest;
import dk.nuuday.smrbo.stock.model.item.UpdateItemResponse;
import dk.nuuday.smrbo.stock.model.item.UpdateSerialItemRequest;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class StockUpdateService {

    private final StockItemService stockItemService;
    private final WorkTasksService workTasksService;
    private final ItemDetailsRepository itemDetailsRepository;
    private final StockItemRepository stockItemRepository;

    public UpdateItemResponse itemMarkedForVisitation(final UpdateItemRequest request, final String tracingId) throws InputErrorException, InternalErrorException {

        log.info(">>> itemMarkedForVisitation: store id {}, itemNumber {}", request.getStoreId(), request.getItem().getItemNumber());
        final var item = findItem(request);
        final var fromStatus = item.getStatus();
        stockItemService.updateStatus(item, StatusType.VISITATION);
        item.setLocation(LocationType.BACK_ROOM);
        item.setRemoved(null);

        stockItemService.createStockItemEvents(item, request.getReason(), request.getEvent());
        stockItemService.itemRemovedFromSellableStock(item, fromStatus, request.getEvent());
        log.info("<<< itemMarkedForVisitation");
        return UpdateItemResponse.builder()
            .result(Result.SUCCESS)
            .message("Item marked for visitation")
            .trackingId(tracingId)
            .build();
    }

    public UpdateItemResponse updateSerialStatus(UpdateSerialItemRequest request, String trackingId) throws InputErrorException, InternalErrorException {
        log.info(">>> updateSerialStatus serialDetail{} status {}", request.getItem().getSerialDetail(), request.getStatus());
        final var stockItem = getStockItem(request.getItem().getSerialDetail());
        final var status = request.getStatus();
        final var existingStatus = stockItem.getStatus();

        if (StatusType.REMOVE_STATUSES.contains(existingStatus) && !StatusType.REMOVE_STATUSES.contains(status)) {
            var itemDetails = itemDetailsRepository.findFirstByItemNumber(stockItem.getItemNumber())
                .orElseThrow(() -> new InternalErrorException("Item details not found for item number " + stockItem.getItemNumber()));

            log.info("Item is added back to stock, setting current value to {}", itemDetails.getCostPrice());
            stockItem.setCurrentValue(itemDetails.getCostPrice());
            stockItem.setFinancialCurrentValue(itemDetails.getCostPrice());
            stockItemRepository.save(stockItem);
        }

        stockItemService.updateStatus(stockItem, status);
        final var event = updateStockItemEvents(stockItem, request, existingStatus);
        if (request.getLocation() != null) {
            stockItem.setLocation(request.getLocation());
        }

        stockItemService.itemsChangedStatus(List.of(stockItem), existingStatus, status, event);

        workTasksService.sendStockUpdateNotification(stockItem.getStatus(), stockItem.getStoreId());

        log.info("<<< updateSerialStatus");

        return UpdateItemResponse.builder()
            .trackingId(trackingId)
            .result(Result.SUCCESS)
            .message("Item status updated")
            .build();
    }

    //find item
    private StockItem findItem(final UpdateItemRequest request) throws InputErrorException {
        final var hasSerialDetails = request.getItem().getSerialDetail() != null && !request.getItem().getSerialDetail().isEmpty();
        //if yes, then find item by serial details
        //if no, then find item by item number
        if (hasSerialDetails) {
            return getStockItem(request.getItem().getSerialDetail());
        } else {
            final var itemNumber = request.getItem().getItemNumber();
            final var storeId = request.getStoreId();
            final var items = stockItemService.findStockItemByItemNumber(itemNumber, storeId);
            if (items != null) {
                //get max item in list
                final var optionalStockItem = items.stream()
                    .filter(i -> i.getStatus() == StatusType.SELLABLE)
                    .min(Comparator.comparing(StockItem::getCreatedAt));

                return optionalStockItem.orElseThrow();
            } else {
                log.error("Item with item number {} not found", itemNumber);
                throw new InputErrorException("Item with item number " + itemNumber + " not found");
            }
        }
    }

    private ItemEventType updateStockItemEvents(final StockItem item, final UpdateSerialItemRequest request, StatusType existingStatus) {
        var itemStatus = item.getStatus();

        var event = request.getEvent() != null ? request.getEvent() : ItemEventType.OTHER_EVENTS;
        if (StatusType.SENT_TO_REPAIR_CENTER.equals(itemStatus) && request.getEvent() == null) {
            event = ItemEventType.ITEM_SENT_TO_REPAIR_CENTER;
        } else if (StatusType.SENT_TO_REPAIR_CENTER.equals(existingStatus)) {
            event = ItemEventType.ITEM_RECEIVED_FROM_REPAIR_CENTER;
        }

        if (StatusType.VISITATION.equals(itemStatus)) {
            stockItemService.createVisitationStockItemEvent(item, request.getEventKey(), request.getEventValue());
        } else {
            stockItemService.createStockItemEvents(item, request.getEventKey(), request.getEventValue(), event);
        }
        return event;
    }

    @NotNull
    private StockItem getStockItem(List<SerialDetail> serialDetails) throws InputErrorException {
        final var item = stockItemService.findStockItemBySerialDetails(serialDetails);
        if (item != null) {
            return item;
        } else {
            log.error("Item with serial details {} not found", serialDetails);
            throw new InputErrorException("Item with serial details " + serialDetails + " not found");
        }
    }

}
