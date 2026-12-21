package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

import static dk.nuuday.smrbo.stock.model.item.ItemEventType.ITEM_MOVED_TO_IN_STORE_STOCK;
import static dk.nuuday.smrbo.stock.model.item.ItemEventType.ITEM_MOVED_TO_RESERVATION_SHELF;

@Service
@RequiredArgsConstructor
@Slf4j
public class StockMoveService {
    private final StockItemService stockItemService;
    private final StockItemRepository stockItemRepository;

    public StockItem moveToReservationDrawer(final String orderId, final StockItem item) throws InternalErrorException {
        log.info("Updating status and location for item {}", item);
        var existingStatus = item.getStatus();
        item.setLocation(LocationType.RESERVATION_DRAWER);
        item.setShipmentReference(orderId);
        stockItemService.updateStatus(item, StatusType.RESERVED);
        log.info("Saving item event with order id {} and item event type {}", orderId, ITEM_MOVED_TO_RESERVATION_SHELF);
        stockItemService.createStockItemEvents(item, ItemEventKeyType.ORDER_ID, orderId, ITEM_MOVED_TO_RESERVATION_SHELF);
        stockItemService.itemsChangedStatus(List.of(item), existingStatus, StatusType.RESERVED, ITEM_MOVED_TO_RESERVATION_SHELF);
        log.info("Saving updated item");
        return stockItemService.saveStockItemEntity(item);
    }

    public StockItem moveFromReservationDrawer(final String orderId, final StockItem item) throws InternalErrorException {
        log.info("Updating status and location for item {}", item);
        var existingStatus = item.getStatus();
        item.setLocation(LocationType.IN_STORE);
        stockItemService.updateStatus(item, StatusType.SELLABLE);
        log.info("Saving item event with order id {} and item event type {}", orderId, ITEM_MOVED_TO_IN_STORE_STOCK);
        stockItemService.createStockItemEvents(item, ItemEventKeyType.ORDER_ID, orderId, ITEM_MOVED_TO_IN_STORE_STOCK);
        stockItemService.itemsChangedStatus(List.of(item), existingStatus, StatusType.SELLABLE, ITEM_MOVED_TO_IN_STORE_STOCK);
        log.info("Saving updated item");
        return stockItemService.saveStockItemEntity(item);
    }

    public Optional<StockItem> getStockItemByItemNumber(final String itemNumber, Integer storeId) {
        return stockItemRepository.findAllByStoreIdItemItemNumberIn(storeId, List.of(itemNumber)).stream().findFirst();
    }

    public Optional<StockItem> getStockItemBySerialDetail(final SerialDetail serialDetail) {
        final var stockItem = stockItemService.findStockItemBySerialDetails(List.of(serialDetail));
        if (stockItem != null) {
            return Optional.of(stockItem);
        }
        return Optional.empty();
    }
}
