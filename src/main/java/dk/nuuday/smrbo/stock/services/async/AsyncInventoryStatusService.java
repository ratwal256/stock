package dk.nuuday.smrbo.stock.services.async;

import dk.nuuday.smrbo.stock.entities.InventoryStatus;
import dk.nuuday.smrbo.stock.entities.InventoryStatusItem;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.frontend.FrontendNotification;
import dk.nuuday.smrbo.stock.model.inventory.InventoryItemCategory;
import dk.nuuday.smrbo.stock.model.inventory.Status;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.StoreItem;
import dk.nuuday.smrbo.stock.repositories.InventoryStatusItemRepository;
import dk.nuuday.smrbo.stock.repositories.InventoryStatusRepository;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.services.FrontendNotifierService;
import dk.nuuday.smrbo.stock.services.StoreItemService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Service
@Slf4j
@RequiredArgsConstructor
public class AsyncInventoryStatusService {
    private final AsyncInventoryStatusItemService asyncInventoryStatusItemService;
    private final InventoryStatusRepository inventoryStatusRepository;
    private final FrontendNotifierService frontendNotifierService;
    private final ItemDetailsRepository itemDetailsRepository;
    private final StoreItemService storeItemService;
    private final InventoryStatusItemRepository inventoryStatusItemRepository;

    @Async("inventoryStatusItemPool")
    public void addItemGroupsToExpectedList(final InventoryStatus inventoryStatus, final List<String> itemGroups) {

        var itemSaveFutures = new ArrayList<CompletableFuture<Void>>();

        saveItemsGroupsAndWait(inventoryStatus, itemGroups, itemSaveFutures);

        final var inventoryStatusForUpdate = inventoryStatusRepository.findById(inventoryStatus.getId()).orElseThrow();
        inventoryStatusForUpdate.setStatus(Status.CREATED);
        inventoryStatusRepository.saveAndFlush(inventoryStatusForUpdate);

        frontendNotifierService.sendNotificationToFrontend(FrontendNotification.builder()
            .type("inventoryStatus")
            .storeId(inventoryStatus.getStoreId())
            .payload("update:" + inventoryStatusForUpdate.getId())
            .build());
    }

    @Async("inventoryStatusItemPool")
    public void addItemsForPartialStatus(final InventoryStatus inventoryStatus) {

        var itemSaveFutures = new ArrayList<CompletableFuture<Void>>();

        final var itemGroups = inventoryStatus.getItemGroups();

        log.info("Cleaning existing items for inventoryStatus {}", inventoryStatus.getId());
        inventoryStatusItemRepository.deleteInventoryStatusItemsByInventoryStatus(inventoryStatus);
        log.info("Cleaned existing items for inventoryStatus {}", inventoryStatus.getId());

        log.info("Adding {} itemNumbers", inventoryStatus.getItemNumbers());
        for (var itemNumber : inventoryStatus.getItemNumbers()) {
            addItemNumberToExpectedList(inventoryStatus, itemNumber);
        }
        log.info("Added {} itemNumbers", inventoryStatus.getItemNumbers().size());

        saveItemsGroupsAndWait(inventoryStatus, itemGroups, itemSaveFutures);

        final var inventoryStatusForUpdate = inventoryStatusRepository.findById(inventoryStatus.getId()).orElseThrow();
        log.info("Updating status to CREATED for inventoryStatus {}", inventoryStatusForUpdate.getId());
        inventoryStatusForUpdate.setStatus(Status.CREATED);
        inventoryStatusRepository.saveAndFlush(inventoryStatusForUpdate);

        frontendNotifierService.sendNotificationToFrontend(FrontendNotification.builder()
            .type("inventoryStatus")
            .storeId(inventoryStatus.getStoreId())
            .payload("update:" + inventoryStatusForUpdate.getId())
            .build());
    }

    private void addItemNumberToExpectedList(final InventoryStatus inventoryStatus, final String itemNumber) {
        final var itemDetails = itemDetailsRepository.findById(itemNumber).orElseThrow();
        final var storeItems = storeItemService.itemsInStock(inventoryStatus.getStoreId(), List.of(itemNumber), null).stream()
            .filter(item -> StatusType.INCLUDE_IN_STATUS.contains(item.getStatus())).toList();

        final var itemSerialType = itemDetails.getItemSerialType();
        final var categoryFromProductType = InventoryItemCategory.fromItemDetails(itemDetails.getDescription(), itemDetails.getProductType());

        if (itemSerialType == ItemDetailType.NONE) {
            log.info("Adding non serialized item number {} to inventory status {} with quantity {}", itemNumber, inventoryStatus.getId(), storeItems.size());
            final var inventoryStatusItem = InventoryStatusItem.builder()
                .inventoryStatus(inventoryStatus)
                .itemNumber(itemNumber)
                .quantity(storeItems.size())
                .countedQuantity(0)
                .adjustedQuantity(0)
                .serialType(itemSerialType)
                .category(categoryFromProductType)
                .build();

            inventoryStatusItemRepository.save(inventoryStatusItem);
        } else {
            log.info("Adding {} serialized items with item number {} to inventory status {}", storeItems.size(), itemNumber, inventoryStatus.getId());
            for (StoreItem items : storeItems) {

                if (items.getItems().isEmpty()) {
                    log.info("Found serialized item with no serials, adding empty serial to inventory status {}", inventoryStatus.getId());
                    final var inventoryStatusItem = InventoryStatusItem.builder()
                        .inventoryStatus(inventoryStatus)
                        .itemNumber(itemNumber)
                        .quantity(1)
                        .countedQuantity(0)
                        .adjustedQuantity(0)
                        .serialType(itemSerialType)
                        .category(categoryFromProductType)
                        .serialValue(" ")
                        .build();

                    inventoryStatusItemRepository.save(inventoryStatusItem);

                } else {

                    items.getItems().forEach(item -> {
                        final var inventoryStatusItem = InventoryStatusItem.builder()
                            .inventoryStatus(inventoryStatus)
                            .itemNumber(itemNumber)
                            .quantity(1)
                            .countedQuantity(0)
                            .adjustedQuantity(0)
                            .serialType(itemSerialType)
                            .category(categoryFromProductType)
                            .serialValue(item.getValue())
                            .build();

                        inventoryStatusItemRepository.save(inventoryStatusItem);
                    });
                }
            }
        }
    }

    private void saveItemsGroupsAndWait(InventoryStatus inventoryStatus, List<String> itemGroups, ArrayList<CompletableFuture<Void>> itemSaveFutures) {
        log.info("Going to save expected items for {} item groups to inventoryStatus {}", itemGroups.size(), inventoryStatus.getId());
        for (final var itemGroup : itemGroups) {
            itemSaveFutures.add(asyncInventoryStatusItemService.saveExpectedItems(inventoryStatus.getStoreId(), inventoryStatus, itemGroup));
        }

        log.info("Waiting for completion of {} item groups", itemGroups.size());
        CompletableFuture.allOf(itemSaveFutures.toArray(new CompletableFuture[0])).join();
        log.info("All tasks completed");
    }

}
