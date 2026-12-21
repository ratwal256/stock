package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.stock.entities.AutomaticReplenishmentStore;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.model.replenisment.UsageCategory;
import dk.nuuday.smrbo.stock.model.stock.StoreItemUsage;
import dk.nuuday.smrbo.stock.repositories.AutomaticReplenishmentStoreRepository;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class StoreUsageService {
    private final StockItemRepository stockItemRepository;
    private final AutomaticReplenishmentStoreRepository automaticReplenishmentStoreRepository;
    private final ItemDetailsRepository itemDetailsRepository;

    @Transactional
    public void updateWeeklyUsage() {
        log.info("Updating weekly usage on all items");

        LocalDateTime startOfDay = LocalDateTime.of(LocalDate.now().minusWeeks(3), LocalTime.MIDNIGHT);

        final var weeklyUsages = stockItemRepository.getStockItemUsage(startOfDay);

        log.info("Updating database with usage for {} item/store combinations", weeklyUsages.size());

        for (StoreItemUsage storeItemUsage : weeklyUsages) {
            final var itemNumber = storeItemUsage.getItemNumber();
            final var storeId = storeItemUsage.getStoreId();
            final var periodUsage = storeItemUsage.getUsage();
            int weeklyUsage = periodUsage.divide(BigDecimal.valueOf(3), 0, RoundingMode.HALF_UP).intValue();
            if (weeklyUsage == 0 && periodUsage.intValue() > 0) {
                weeklyUsage = 1;
            }
            automaticReplenishmentStoreRepository.updateAverageWeeklyUsage(itemNumber, storeId, weeklyUsage);
        }

        log.info("Finished updating weekly usage");
    }

    @Async
    public void updateStoreUsageCategories(final String itemGroupCode, final Map<Integer, UsageCategory> storeUsageCategories) {
        log.info("Updating store usage categories for item group {} with {}", itemGroupCode, storeUsageCategories);
        final var itemsNumbers = itemDetailsRepository.findAllByItemGroup(itemGroupCode).stream()
            .map(ItemDetail::getItemNumber)
            .toList();

        final var automaticReplenishmentStores = automaticReplenishmentStoreRepository.getAllFromItemNumbers(itemsNumbers);

        for (AutomaticReplenishmentStore automaticReplenishmentStore : automaticReplenishmentStores) {
            UsageCategory usageCategory = storeUsageCategories.get(automaticReplenishmentStore.getStoreId());
            if (usageCategory != null && automaticReplenishmentStore.getUsageCategory() != usageCategory) {
                automaticReplenishmentStore.setUsageCategory(usageCategory);
                automaticReplenishmentStoreRepository.save(automaticReplenishmentStore);
            }
        }
    }

}
