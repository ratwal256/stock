package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AddItemResponse;
import dk.nuuday.smrbo.stock.model.item.AddNonSerialItemRequest;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;

@Service
@RequiredArgsConstructor
@Slf4j
public class NonSerialStockAddService {
    private final StockItemService stockItemService;
    private final ItemDetailService itemDetailService;
    private final StoreItemService storeItemService;

    public AddItemResponse addStockItem(final AddNonSerialItemRequest request, final String tracingId) throws InputErrorException, InternalErrorException {
        log.info(">>> addStockItem: store id {}, itemNumber {}", request.getStoreId(), request.getItemNumber());

        var itemNumber = request.getItemNumber();
        var irisItem = itemDetailService.requireOne(itemNumber);
        var itemDetail = storeItemService.itemDetailsBuilder(itemNumber);
        if (itemDetail != null && ItemDetailType.NONE.equals(itemDetail.getItemSerialType())) {
            var irisItemCost = irisItem.getCostPrice();
            var itemCount = request.getItemCount();
            var stockItems = new ArrayList<StockItem>();
            for (int i = 0; i < itemCount; i++) {
                var newStockItem = stockItemService.createStockItem(itemNumber, request.getStoreId(), irisItemCost != null ? irisItemCost : BigDecimal.ZERO, request.getStatus());

                if (request.getEvent().equals(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)) {
                    stockItemService.createStockItemEvents(newStockItem, request.getEventKey(), request.getEventValue(), request.getEvent(), request.getSecondaryKey(), request.getSecondaryValue());
                } else {
                    stockItemService.createStockItemEvents(newStockItem, request.getEventKey(), request.getEventValue(), request.getEvent());
                }

                if (StatusType.VISITATION.equals(newStockItem.getStatus())) {
                    stockItemService.createVisitationStockItemEvent(newStockItem, request.getEventKey(), request.getEventValue());
                }
                stockItems.add(newStockItem);
            }
            stockItemService.itemsAdded(stockItems, request.getEvent());

            log.info("<<< addStockItem");
            return AddItemResponse.builder()
                .trackingId(tracingId)
                .result(Result.SUCCESS)
                .message("Item added to store")
                .build();
        } else {
            throw new InputErrorException("Cannot add item with itemNumber " + itemNumber + " since it is not, non serialized item.");
        }
    }
}
