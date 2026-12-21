package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemChangeValueOverview;
import dk.nuuday.smrbo.stock.model.item.ItemChangeValueOverviewResponse;
import dk.nuuday.smrbo.stock.model.item.ItemChangeValueRequest;
import dk.nuuday.smrbo.stock.model.item.ItemChangeValueStore;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.StoreItem;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.facade.StoreFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ItemChangeValueService {
    private final StockItemService stockItemService;
    private final ItemDetailsRepository itemDetailsRepository;
    private final StoreItemService storeItemService;
    private final StoreFacadeService storeFacadeService;
    private final StoreItemValueService storeItemValueService;
    private final StockItemRepository stockItemRepository;
    private final AccountingEventService accountingEventService;

    public ItemChangeValueOverviewResponse getItemChangeValueOverview(@NotNull String itemNumber, String trackingId) throws InputErrorException {
        final var itemDetail = itemDetailsRepository.findById(itemNumber).orElse(null);
        if (itemDetail == null) {
            throw new InputErrorException("Item number not found in NuuStock: " + itemNumber);
        }

        final var sellableItems = storeItemService.itemsInStock(null, List.of(itemNumber), StatusType.SELLABLE);

        // Only return overview for stores that have the item in stock.
        final var stores = storeFacadeService.getStores().stream()
            .filter(store -> sellableItems.stream().anyMatch(it -> it.getStoreId().equals(store.getAoId())))
            .map(store -> {
                try {
                    return ItemChangeValueStore.builder()
                        .storeId(store.getAoId())
                        .storeName(store.getName())
                        .currentValue(storeItemValueService.getCurrentAverageValue(itemNumber, store.getAoId()))
                        .currentStock((int) sellableItems.stream()
                            .filter(it -> it.getStoreId().equals(store.getAoId()))
                            .count())
                        .build();
                } catch (InternalErrorException e) {
                    throw new RuntimeException(e);
                }
            })
            .toList();

        return ItemChangeValueOverviewResponse.builder()
            .trackingId(trackingId)
            .result(Result.SUCCESS)
            .message("Returning change value overview for itemNumber: " + itemNumber)
            .overview(ItemChangeValueOverview.builder()
                .costPrice(itemDetail.getCostPrice())
                .itemNumber(itemDetail.getItemNumber())
                .description(itemDetail.getDescription())
                .assortmentStatus(itemDetail.getAssortmentStatus())
                .stores(stores)
                .build())
            .build();
    }

    public ItemChangeValueOverviewResponse changeItemValue(@NotNull String itemNumber, @NotNull ItemChangeValueRequest request, String trackingId) throws InputErrorException, InternalErrorException {
        log.info(">>> changeItemValue: itemNumber {}, request {}", itemNumber, request);

        final var sellableItems = storeItemService.itemsInStock(null, List.of(itemNumber), StatusType.SELLABLE);
        final var itemDetails = itemDetailsRepository.findFirstByItemNumber(itemNumber)
            .orElseThrow(() -> new InternalErrorException("Item details not found for item number: " + itemNumber));

        for (var store : request.getStores()) {
            final var stockItems = sellableItems.stream()
                .filter(it -> it.getStoreId().equals(store))
                .toList();

            for (StoreItem storeItem : stockItems) {
                final var stockItem = stockItemRepository.findById(storeItem.getStockItemId()).orElseThrow(
                    () -> new InternalErrorException("Stock item not found: " + storeItem.getStockItemId()));

                final var oldValue = stockItem.getCurrentValue();
                final var valueChange = request.getNewValue().subtract(oldValue);
                stockItem.setCurrentValue(request.getNewValue());
                stockItem.setFinancialCurrentValue(request.getNewValue());
                if (itemDetails.getItemSerialType() == ItemDetailType.NONE) {
                    log.info("Item number {} is not serialized, setting costPrice to {} in storeId {} for stock item id {}", itemNumber, request.getNewValue(), store, stockItem.getId());
                    stockItem.setCostPrice(request.getNewValue());
                }

                stockItemService.createStockItemEvents(stockItem, ItemEventKeyType.VALUE_CHANGE, valueChange.toString(), ItemEventType.ITEM_VALUE_WRITE_DOWN);
                stockItemService.saveStockItemEntity(stockItem);

                storeItemValueService.setStoreItemValue(itemNumber, store, request.getNewValue());

                accountingEventService.handleItemWriteDown(stockItem, oldValue, request.getCostCenter());
            }
        }

        ItemChangeValueOverviewResponse updatedOverview = getItemChangeValueOverview(itemNumber, trackingId);
        updatedOverview.setMessage("Item value changed");
        return updatedOverview;
    }
}
