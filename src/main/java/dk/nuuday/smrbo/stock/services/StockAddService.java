package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AddItemRequest;
import dk.nuuday.smrbo.stock.model.item.AddItemResponse;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Slf4j
public class StockAddService {
    private final StockItemService stockItemService;
    private final ItemDetailService itemDetailService;

    public AddItemResponse addStockItem(final AddItemRequest request, final String tracingId) throws InputErrorException, InternalErrorException {
        log.info(">>> addStockItem: store id {}, itemNumber {}", request.getStoreId(), request.getItem());

        var itemNumber = request.getItem().getItemNumber();
        var serialDetails = request.getItem().getSerialDetail();
        var irisItem = itemDetailService.requireOne(itemNumber);

        if (serialDetails != null && !serialDetails.isEmpty()) {
            log.info("Checking if item with serial details {} already exists", request.getItem().getSerialDetail());
            var existingItem = stockItemService.findStockItemBySerialDetails(request.getItem().getSerialDetail());
            if (existingItem != null) {
                handleExistingStockItem(request, existingItem, irisItem);
            } else {
                createNewStockItem(request, irisItem);
            }
        } else {
            log.error("Item serial details is missing {}.", request);
            throw new InputErrorException("Item serial details is missing.");
        }

        log.info("<<< addStockItem");
        return AddItemResponse.builder()
            .trackingId(tracingId)
            .result(Result.SUCCESS)
            .message("Item added to store")
            .build();
    }

    private void createNewStockItem(@NotNull AddItemRequest request,
                                    @NotNull ItemDetail irisItem) throws InternalErrorException {

        var irisItemCost = irisItem.getCostPrice();
        var itemNumber = irisItem.getItemNumber();
        var storeId = request.getStoreId();
        var status = request.getStatus() != null ? request.getStatus() : StatusType.SELLABLE;

        var newStockItem = stockItemService.createStockItem(itemNumber, storeId, irisItemCost != null ? irisItemCost : BigDecimal.ZERO, status);
        request.getItem().getSerialDetail().forEach(serialDetail ->
            stockItemService.createStockItemDetail(newStockItem, serialDetail)
        );
        if (request.getEvent().equals(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)){

            stockItemService.createStockItemEvents(newStockItem, request.getEventKey(), request.getEventValue(), request.getEvent(),request.getSecondaryKey(),request.getSecondaryValue());

        }else {
            stockItemService.createStockItemEvents(newStockItem, request.getEventKey(), request.getEventValue(), request.getEvent());
        }

        if (StatusType.VISITATION.equals(newStockItem.getStatus())) {
            stockItemService.createVisitationStockItemEvent(newStockItem, request.getEventKey(), request.getEventValue());
        }

        stockItemService.itemAdded(newStockItem, request.getEvent());
    }

    private void handleExistingStockItem(@NotNull AddItemRequest request,
                                         @NotNull StockItem existingItem,
                                         @NotNull ItemDetail irisItem) throws InputErrorException, InternalErrorException {

        final var storeId = request.getStoreId();
        var serialDetails = request.getItem().getSerialDetail();

        if (existingItem.getRemoved() == null && existingItem.getStoreId().equals(storeId)) {
            log.error("This item already present in this store. Serial details {}", serialDetails);
            throw new InputErrorException("This item is already present in this store. Serial details" + serialDetails);
        } else {

            log.info("Item already exists in another store or was removed. Updating status to {} and storeId to {}", request.getStatus(), request.getStoreId());
            final var costPrice = irisItem.getCostPrice() != null ? irisItem.getCostPrice() : BigDecimal.ZERO;
            final var fromStatus = existingItem.getStatus();
            final var toStatus = request.getStatus() != null ? request.getStatus() : StatusType.SELLABLE;
            stockItemService.updateStatus(existingItem, toStatus);
            existingItem.setStoreId(request.getStoreId());
            existingItem.setLocation(LocationType.IN_STORE);
            existingItem.setRemoved(null);
            existingItem.setCostPrice(costPrice);
            existingItem.setCurrentValue(costPrice);
            existingItem.setFinancialCurrentValue(costPrice);
            final var existingItemNumber = existingItem.getItemNumber();
            final var requestItemNumber = request.getItem() != null ? request.getItem().getItemNumber() : null;
            if (!Objects.equals(existingItemNumber, requestItemNumber) && requestItemNumber != null) {
                existingItem.setItemNumber(requestItemNumber);
            }

            if (request.getEvent().equals(ItemEventType.ITEM_RECEIVED_FROM_SUPPLIER)){
                stockItemService.createStockItemEvents(existingItem, request.getEventKey(), request.getEventValue(), request.getEvent(),request.getSecondaryKey(),request.getSecondaryValue());
            }
            else {
                stockItemService.createStockItemEvents(existingItem, request.getEventKey(), request.getEventValue(), request.getEvent());
            }
            stockItemService.itemsChangedStatus(List.of(existingItem), fromStatus, toStatus, request.getEvent());
        }
    }
}
