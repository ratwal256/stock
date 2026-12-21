package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.model.store.StoreDetails;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.stock.entities.ItemGroup;
import dk.nuuday.smrbo.stock.entities.ItemGroupStoreUsageCategory;
import dk.nuuday.smrbo.stock.model.replenisment.StoreUsageCategory;
import dk.nuuday.smrbo.stock.model.replenisment.StoreUsageCategoryUpdate;
import dk.nuuday.smrbo.stock.model.replenisment.UpdateItemGroupStoreUsageCategory;
import dk.nuuday.smrbo.stock.model.replenisment.UsageCategory;
import dk.nuuday.smrbo.stock.repositories.ItemGroupRepository;
import dk.nuuday.smrbo.stock.repositories.ItemGroupStoreUsageCategoryRepository;
import dk.nuuday.smrbo.stock.services.facade.StoreFacadeService;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ItemGroupStoreUsageCategoryService {
    private final ItemGroupStoreUsageCategoryRepository itemGroupStoreUsageCategoryRepository;
    private final StoreFacadeService storeFacadeService;
    private final ItemGroupRepository itemGroupRepository;
    private final StoreUsageService storeUsageService;

    public Map<UsageCategory, List<StoreUsageCategory>> getGroupedStores(@NotNull String itemGroupCode) throws InputErrorException {
        final var itemGroup = itemGroupRepository.findById(itemGroupCode).orElseThrow(() -> new InputErrorException("Item group with code " + itemGroupCode + " does not exist"));
        final var storeNames = getStoreNamesMap();
        final var storeCategories = getExistingStoreGroupings(itemGroup, storeNames);

        return createResponse(storeCategories, storeNames);
    }

    public Map<UsageCategory, List<StoreUsageCategory>> updateStoresGrouping(@NotNull final String itemGroupCode, @NotNull final UpdateItemGroupStoreUsageCategory request) throws InputErrorException {
        final var storeNames = getStoreNamesMap();
        final var itemGroup = itemGroupRepository.findById(itemGroupCode).orElseThrow(() -> new InputErrorException("Item group with code " + itemGroupCode + " does not exist"));

        final var storeCategories = getExistingStoreGroupings(itemGroup, storeNames);

        Map<Integer, UsageCategory> storeUsageCategories = new TreeMap<>();
        for (final var entry : request.getStores().entrySet()) {
            for (StoreUsageCategoryUpdate storeUsageCategory : entry.getValue()) {
                final var storeCategory = storeCategories.stream()
                    .filter(sc -> sc.getStoreId().equals(storeUsageCategory.getStoreId()))
                    .findFirst()
                    .orElseThrow(() -> new InputErrorException("Store with id " + storeUsageCategory.getStoreId() + " does not exist"));

                storeCategory.setUsageCategory(entry.getKey());
                storeCategory.setItemGroup(itemGroup);
                storeUsageCategories.put(storeCategory.getStoreId(), storeCategory.getUsageCategory());
                itemGroupStoreUsageCategoryRepository.save(storeCategory);
            }
        }

        storeUsageService.updateStoreUsageCategories(itemGroupCode, storeUsageCategories);

        return createResponse(storeCategories, storeNames);
    }

    private static Map<UsageCategory, List<StoreUsageCategory>> createResponse(final List<ItemGroupStoreUsageCategory> storeCategories, final Map<Integer, String> storeNames) {
        return storeCategories.stream()
            .map(storeCategory -> new StoreUsageCategory(storeCategory.getStoreId(), storeNames.get(storeCategory.getStoreId()), storeCategory.getUsageCategory()))
            .collect(Collectors.groupingBy(StoreUsageCategory::getUsageCategory));
    }

    private List<ItemGroupStoreUsageCategory> getExistingStoreGroupings(final ItemGroup itemGroup, final Map<Integer, String> storeNames) {
        final var storeCategories = itemGroupStoreUsageCategoryRepository.findAllByItemGroup(itemGroup);
        addMissingStores(storeNames, storeCategories);
        return storeCategories;
    }

    private Map<Integer, String> getStoreNamesMap() {
        return storeFacadeService.getStores().stream()
            .collect(Collectors.toMap(StoreDetails::getAoId, StoreDetails::getName));
    }

    private static void addMissingStores(final Map<Integer, String> storeNames, final List<ItemGroupStoreUsageCategory> storeCategories) {
        for (Integer storeId : storeNames.keySet()) {
            if (storeCategories.stream().noneMatch(storeCategory -> storeCategory.getStoreId().equals(storeId))) {
                storeCategories.add(ItemGroupStoreUsageCategory.builder()
                    .storeId(storeId)
                    .usageCategory(UsageCategory.LOW)
                    .build());
            }
        }
    }
}
