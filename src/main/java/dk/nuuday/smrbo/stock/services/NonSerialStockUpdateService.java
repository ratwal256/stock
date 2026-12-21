package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.UpdateItemResponse;
import dk.nuuday.smrbo.stock.model.item.UpdateStatusNonSerialItemRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NonSerialStockUpdateService {
    private final StockItemService stockItemService;
    private final StoreItemService storeItemService;
    private final WorkTasksService workTasksService;

    public UpdateItemResponse updateNonSerialStatus(final UpdateStatusNonSerialItemRequest request, final String tracingId) throws InputErrorException, InternalErrorException {
        log.info(">>> updateNonSerialStatus: store id {}, itemNumber {}", request.getStoreId(), request.getItemNumber());
        var items = getNonSerialItems(request.getItemNumber(), request.getStoreId(), request.getItemCount(), request.getFromStatus());
        List<StockItem> itemsToUpdate = items.stream().limit(request.getItemCount()).toList();
        updateStockItems(itemsToUpdate, request);
        stockItemService.itemsChangedStatus(itemsToUpdate, request.getFromStatus(), request.getToStatus(), request.getEvent());
        workTasksService.sendStockUpdateNotification(request.getToStatus(), request.getStoreId());
        log.info("<<< changeStatusNonSerialStockItem");
        return UpdateItemResponse.builder()
            .trackingId(tracingId)
            .result(Result.SUCCESS)
            .message("Items updated.")
            .build();
    }

    private List<StockItem> getNonSerialItems(String itemNumber, Integer storeId, Integer itemCount, StatusType status) throws InputErrorException, InternalErrorException {

        var itemDetail = storeItemService.itemDetailsBuilder(itemNumber);
        if (itemDetail == null || !(ItemDetailType.NONE.equals(itemDetail.getItemSerialType()))) {
            throw new InputErrorException("Cannot update item with itemNumber " + itemNumber + " since it is not, non serialized item.");
        }

        var items = storeItemService.stockItems(storeId, List.of(itemNumber), status);
        if (itemCount > items.size()) {
            throw new InputErrorException("Wrong item count, " + itemCount + ", available items " + items.size());
        }
        return items;
    }

    private void updateStockItems(final List<StockItem> stockItems, final UpdateStatusNonSerialItemRequest request) {
        stockItems.forEach(item -> {
            stockItemService.updateStatus(item, request.getToStatus());

            if (request.getLocation() != null) {
                log.info("Changing location to {}", request.getLocation());
                item.setLocation(request.getLocation());
            }

            if (request.getToStoreId() != null) {
                log.info("Changing storeId to {}", request.getToStoreId());
                item.setStoreId(request.getToStoreId());
                log.info("Setting the cost price to the current value {} on item id {}", item.getCurrentValue(), item.getId());
                item.setCostPrice(item.getCurrentValue());
                item.setFinancialCurrentValue(item.getCurrentValue());
            }

            final var event = request.getEvent() != null ? request.getEvent() : ItemEventType.OTHER_EVENTS;

            stockItemService.createStockItemEvents(item, request.getEventKey(), request.getEventValue(), event);
            if (StatusType.VISITATION.equals(item.getStatus())) {
                stockItemService.createVisitationStockItemEvent(item, request.getEventKey(), request.getEventValue());
            }
        });
    }
}
