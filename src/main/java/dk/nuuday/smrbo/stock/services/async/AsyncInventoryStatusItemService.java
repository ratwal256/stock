package dk.nuuday.smrbo.stock.services.async;

import dk.nuuday.smrbo.stock.entities.InventoryStatus;
import dk.nuuday.smrbo.stock.entities.InventoryStatusItem;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.inventory.InventoryItemCategory;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.repositories.InventoryStatusItemRepository;
import dk.nuuday.smrbo.stock.repositories.InventoryStatusRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;

@Service
@Slf4j
@RequiredArgsConstructor
public class AsyncInventoryStatusItemService {
    private final InventoryStatusRepository inventoryStatusRepository;
    private final InventoryStatusItemRepository inventoryStatusItemRepository;


    public CompletableFuture<Void> saveExpectedItems(Integer storeId, InventoryStatus inventoryStatus, String itemGroup) {
        final var expectedCounts = inventoryStatusRepository.getExpectedCountsFromItemGroup(storeId, itemGroup, StatusType.INCLUDE_IN_STATUS);
        log.info("Adding {} item numbers to inventory status {}", expectedCounts.size(), inventoryStatus.getId());

        final var items = new ArrayList<InventoryStatusItem>();

        expectedCounts.forEach(itemSummary -> {
            final var serialType = itemSummary.getDetail() == null ? ItemDetailType.NONE : ItemDetailType.valueOf(itemSummary.getDetail());
            Integer quantity = itemSummary.getCount();
            Integer inventoryItemRecords = 1;

            if (serialType != ItemDetailType.NONE && StringUtils.isBlank(itemSummary.getValue())) {
                log.info("Item {} has serial type {} but no serial value, setting quantity to 1 and creating {} item records", itemSummary.getItemNumber(), serialType, inventoryItemRecords);
                inventoryItemRecords = quantity;
                quantity = 1;
            }

            for (int i = 0; i < inventoryItemRecords; i++) {
                items.add(InventoryStatusItem.builder()
                    .inventoryStatus(inventoryStatus)
                    .itemNumber(itemSummary.getItemNumber())
                    .quantity(quantity)
                    .category(InventoryItemCategory.fromItemDetails(itemSummary.getDescription(), itemSummary.getProductType()))
                    .countedQuantity(0)
                    .adjustedQuantity(0)
                    .serialType(serialType)
                    .serialValue(itemSummary.getValue())
                    .build());
            }
        });

        inventoryStatusItemRepository.saveAll(items);

        log.info("Done saving");

        return CompletableFuture.completedFuture(null);
    }
}
