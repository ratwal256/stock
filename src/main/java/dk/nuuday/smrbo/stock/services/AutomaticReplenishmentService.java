package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.model.shipping.BasketOverviewItem;
import dk.nuuday.smrbo.model.shipping.DistributionKeyValue;
import dk.nuuday.smrbo.model.shipping.ItemQuantity;
import dk.nuuday.smrbo.model.shipping.OrderItemPendingShipment;
import dk.nuuday.smrbo.model.shipping.StoreShipment;
import dk.nuuday.smrbo.model.shipping.StoreShipmentItem;
import dk.nuuday.smrbo.model.store.StoreDetails;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.stock.entities.AutomaticReplenishment;
import dk.nuuday.smrbo.stock.entities.AutomaticReplenishmentStore;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.mappers.AutomaticReplenishmentMapper;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentDetails;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentStoreDetails;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentStoreItem;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentUpdate;
import dk.nuuday.smrbo.stock.model.replenisment.MinimumStockLevel;
import dk.nuuday.smrbo.stock.model.replenisment.UsageCategory;
import dk.nuuday.smrbo.stock.model.stock.StoreItemSupply;
import dk.nuuday.smrbo.stock.repositories.AutomaticReplenishmentRepository;
import dk.nuuday.smrbo.stock.repositories.AutomaticReplenishmentStoreRepository;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.facade.ShippingFacadeService;
import dk.nuuday.smrbo.stock.services.facade.StoreFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class AutomaticReplenishmentService {
    private final ItemDetailsRepository itemDetailsRepository;
    private final AutomaticReplenishmentRepository automaticReplenishmentRepository;
    private final AutomaticReplenishmentStoreRepository automaticReplenishmentStoreRepository;
    private final AutomaticReplenishmentMapper automaticReplenishmentMapper;
    private final StoreFacadeService storeFacadeService;
    private final ShippingFacadeService shippingFacadeService;
    private final StockItemRepository stockItemRepository;
    private final StoreUsageService storeUsageService;

    public void executeAutomaticReplenishment() throws InternalErrorException {
        log.info("Executing automatic replenishment");

        storeUsageService.updateWeeklyUsage();

        final var stores = storeFacadeService.getStores();

        for (final StoreDetails store : stores) {
            log.info("Handling store {}/{}", store.getAoId(), store.getName());

            final var automaticReplenishmentItems = automaticReplenishmentStoreRepository.findAllByStoreId(store.getAoId());

            final var itemNumbers = automaticReplenishmentItems.stream()
                .map(AutomaticReplenishmentStoreItem::getItemNumber).toList();

            log.info("{} itemNumbers configured for store", itemNumbers.size());
            if (itemNumbers.isEmpty()) {
                continue;
            }

            final var stockInventory = stockItemRepository.countStoreInventory(store.getAoId(), itemNumbers);

            log.info("Stock inventory found for {} itemNumbers", stockInventory.size());

            final var basketItems = shippingFacadeService.getBasketItems(store.getAoId());
            log.info("Basket loaded with {} items", basketItems.size());

            final var storeShipments = shippingFacadeService.itemsInTransit(store.getAoId());
            log.info("{} Non completed shipments to store found", storeShipments.size());

            final var itemsPendingShipment = shippingFacadeService.getOrderItemsPendingShipment(store.getAoId());
            log.info("{} items pending shipment to store found", itemsPendingShipment.size());

            final Map<String, Integer> itemsToOrder = new TreeMap<>();

            for (AutomaticReplenishmentStoreItem storeItemConfiguration : automaticReplenishmentItems) {

                final var itemNumber = storeItemConfiguration.getItemNumber();

                final var configuredMinimumStock = getMinimumStock(storeItemConfiguration);
                final var usageAdjustedMinimumStock = getUsageAdjustedMinimumStock(storeItemConfiguration);
                final var minimumStock = Math.max(configuredMinimumStock, usageAdjustedMinimumStock);
                final var itemDetailsOptional = itemDetailsRepository.findFirstByItemNumber(itemNumber);
                boolean automaticReplenishment = itemDetailsOptional.map(ItemDetail::getAutomaticReplenishment).orElse(false);

                log.info("itemNumber {}: Configured minimum stock {}, usage adjusted minimum stock {}, minimum stock {}",
                    itemNumber, configuredMinimumStock, usageAdjustedMinimumStock, minimumStock);

                if (!automaticReplenishment) {
                    continue;
                }
                if (minimumStock == 0) {
                    continue;
                }

                final var currentStock = getCurrentStock(stockInventory, itemNumber);
                final var currentInBasket = getCurrentInBasket(basketItems, itemNumber);
                final var currentPendingShipment = getCurrentPendingShipment(itemsPendingShipment, itemNumber);
                final var currentInShipments = getCurrentInShipments(storeShipments, itemNumber);
                log.info("itemNumber {}: Minimum stock {}, current stock {}, current in basket {}, current pending shipment {}, current in shipments {}", itemNumber, minimumStock, currentStock, currentInBasket, currentPendingShipment, currentInShipments);
                if (minimumStock > currentStock + currentInBasket + currentPendingShipment + currentInShipments) {
                    final var quantityToOrder = minimumStock - currentStock - currentInBasket - currentPendingShipment - currentInShipments;
                    log.info("Ordering quantity {} of {}", quantityToOrder, itemNumber);
                    itemsToOrder.put(itemNumber, quantityToOrder);
                }
            }

            if (!itemsToOrder.isEmpty()) {
                log.info("Ordering {} items for store {}", itemsToOrder.size(), store.getAoId());
                shippingFacadeService.bulkAddAutomaticReplenishment(store.getAoId(), itemsToOrder);
            }

        }

        log.info("Job completed");
    }

    private Integer getCurrentPendingShipment(@NotNull final List<OrderItemPendingShipment> itemsPendingShipment, @NotNull final String itemNumber) {
        return itemsPendingShipment.stream()
            .filter(item -> item.getItemNumber().equals(itemNumber))
            .map(OrderItemPendingShipment::getItemsMissing)
            .reduce(0, Integer::sum);
    }

    private Integer getCurrentInShipments(@NotNull final List<StoreShipment> storeShipments, @NotNull String itemNumbers) {
        return storeShipments.stream().map(StoreShipment::getItems)
            .flatMap(List::stream)
            .filter(storeShipmentItem -> storeShipmentItem.getItemNumber().equals(itemNumbers))
            .map(StoreShipmentItem::getExpectedQuantity)
            .reduce(0, Integer::sum);
    }

    private Integer getCurrentInBasket(@NotNull final List<BasketOverviewItem> basketItems, @NotNull final String itemNumber) {
        return basketItems.stream().filter(basketItem -> basketItem.getItemNumber().equals(itemNumber))
            .findFirst()
            .map(BasketOverviewItem::getQuantity)
            .map(ItemQuantity::getTotal)
            .orElse(0);
    }

    private Integer getCurrentStock(@NotNull final List<StoreItemSupply> stockInventory, @NotNull final String itemNumber) {
        return stockInventory.stream().filter(stockItem -> stockItem.getItemNumber().equals(itemNumber))
            .findFirst().map(StoreItemSupply::getSupplyCount).orElse(0);
    }

    private Integer getMinimumStock(@NotNull final AutomaticReplenishmentStoreItem storeItemConfiguration) {
        if (storeItemConfiguration.getMinimumStock() != null) {
            log.info("Using configured minimum stock {} itemNumber {}", storeItemConfiguration.getMinimumStock(), storeItemConfiguration.getItemNumber());
            return storeItemConfiguration.getMinimumStock();
        }

        final var usageCategoryMinimumStock = switch (storeItemConfiguration.getUsageCategory()) {
            case HIGH -> storeItemConfiguration.getHighUsageMinimumStock();
            case MEDIUM -> storeItemConfiguration.getMediumUsageMinimumStock();
            case LOW -> storeItemConfiguration.getLowUsageMinimumStock();
        };

        if (usageCategoryMinimumStock != null) {
            log.info("Using configured usage category minimum stock {} itemNumber {}", usageCategoryMinimumStock, storeItemConfiguration.getItemNumber());
        }

        return Objects.requireNonNullElseGet(usageCategoryMinimumStock, storeItemConfiguration::getDefaultMinimumStock);
    }

    public Integer getUsageAdjustedMinimumStock(@NotNull final AutomaticReplenishmentStoreItem itemConfiguration) throws InternalErrorException {

        final Boolean usageCategoryAutomaticAdjustment = getUsageCategoryAutomaticAdjustment(itemConfiguration);

        final boolean itemAutomaticAdjustment = itemConfiguration.getAutomaticAdjustment() != null && itemConfiguration.getAutomaticAdjustment();
        final boolean usageCategoryAutomaticAdjustmentNotNull = usageCategoryAutomaticAdjustment != null && usageCategoryAutomaticAdjustment;
        final boolean automaticAdjustment = itemAutomaticAdjustment || usageCategoryAutomaticAdjustmentNotNull || itemConfiguration.getDefaultAutomaticAdjustment();

        if (automaticAdjustment && itemConfiguration.getDistributionKeyId() != null) {
            final var distributionKey = shippingFacadeService.getDistributionKey(itemConfiguration.getDistributionKeyId()).orElseThrow(() -> new InternalErrorException("Distribution key not found"));

            final var dayOfWeek = LocalDate.now().getDayOfWeek();

            var percent = distributionKey.getDistributionKeyValues().stream().filter(distributionKeyValue -> distributionKeyValue.getKey().equals(dayOfWeek.name()))
                .findFirst().map(DistributionKeyValue::getValue).orElse(BigDecimal.ZERO);

            var quantity = BigDecimal.valueOf(itemConfiguration.getAverageWeeklyUsage()).multiply(percent.divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP));
            var roundedQuantity = getRoundedQuantity(quantity);

            log.info("Using distribution key {} for itemNumber {} dayOfWeek {} percent {} quantity {} roundedQuantity {}", itemConfiguration.getDistributionKeyId(), itemConfiguration.getItemNumber(), dayOfWeek, percent, quantity, roundedQuantity);
            return roundedQuantity;
        }

        return 0;
    }

    private static Boolean getUsageCategoryAutomaticAdjustment(@NotNull AutomaticReplenishmentStoreItem itemConfiguration) {
        return switch (itemConfiguration.getUsageCategory()) {
            case HIGH -> itemConfiguration.getHighUsageAutomaticAdjustment();
            case MEDIUM -> itemConfiguration.getMediumUsageAutomaticAdjustment();
            case LOW -> itemConfiguration.getLowUsageAutomaticAdjustment();
        };
    }

    public Optional<AutomaticReplenishmentDetails> getAutomaticReplenishmentDetails(String itemNumber) {
        final var itemDetails = itemDetailsRepository.findFirstByItemNumber(itemNumber);
        if (itemDetails.isEmpty()) {
            return Optional.empty();
        }

        AutomaticReplenishment automaticReplenishment;
        var automaticReplenishmentOptional = automaticReplenishmentRepository.findById(itemNumber);
        if (automaticReplenishmentOptional.isEmpty()) {
            automaticReplenishment = AutomaticReplenishment.builder()
                .itemNumber(itemNumber)
                .defaultAutomaticAdjustment(false)
                .defaultMinimumStock(0)
                .build();
            automaticReplenishment = automaticReplenishmentRepository.save(automaticReplenishment);
        } else {
            automaticReplenishment = automaticReplenishmentOptional.get();
        }

        final var stores = getStores(automaticReplenishment);

        final var details = automaticReplenishmentMapper.toAutomaticReplenishmentDetails(automaticReplenishment);
        if (automaticReplenishment.getDistributionKeyId() != null) {
            details.setDistributionKey(shippingFacadeService.getDistributionKey(automaticReplenishment.getDistributionKeyId()).orElse(null));
        }

        var storeDetails = automaticReplenishment.getStores().stream()
            .map(automaticReplenishmentMapper::toAutomaticReplenishmentDetails)
            .toList();

        for (AutomaticReplenishmentStoreDetails storeDetail : storeDetails) {
            // Default to zero, but then calculate
            storeDetail.setDailyMinimumStock(new EnumMap<>(Map.of(DayOfWeek.MONDAY, 0,
                DayOfWeek.TUESDAY, 0,
                DayOfWeek.WEDNESDAY, 0,
                DayOfWeek.THURSDAY, 0,
                DayOfWeek.FRIDAY, 0,
                DayOfWeek.SATURDAY, 0,
                DayOfWeek.SUNDAY, 0)));
            if (details.getDistributionKey() != null
                && storeDetail.getAverageWeeklyUsage() != null
                && storeDetail.getAverageWeeklyUsage() > 0) {

                for (DistributionKeyValue distributionKeyValue : details.getDistributionKey().getDistributionKeyValues()) {
                    var percent = distributionKeyValue.getValue();
                    var quantity = BigDecimal.valueOf(storeDetail.getAverageWeeklyUsage()).multiply(percent.divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP));
                    var roundedQuantity = getRoundedQuantity(quantity);

                    storeDetail.getDailyMinimumStock().put(DayOfWeek.valueOf(distributionKeyValue.getKey()), roundedQuantity);
                }
            }
        }

        details.setStores(storeDetails.stream().collect(Collectors.groupingBy(AutomaticReplenishmentStoreDetails::getUsageCategory)));

        details.getStores().values().forEach(usageCategory -> usageCategory.forEach(storeConfig -> stores.stream().filter(store -> store.getAoId().equals(storeConfig.getStoreId()))
            .findFirst().ifPresent(store -> storeConfig.setStoreName(store.getName()))));

        return Optional.of(details);
    }

    private int getRoundedQuantity(final @jakarta.validation.constraints.NotNull BigDecimal storeQuantity) {
        if (storeQuantity.remainder(BigDecimal.ONE).compareTo(new BigDecimal("0.30")) >= 0) {
            // If it's .30 or greater, round up using CEILING mode
            return storeQuantity.setScale(0, RoundingMode.CEILING).intValue();
        } else {
            // If it's less than .30, round down using DOWN mode
            return storeQuantity.setScale(0, RoundingMode.DOWN).intValue();
        }
    }

    @NotNull
    private List<StoreDetails> getStores(AutomaticReplenishment automaticReplenishment) {
        final var stores = storeFacadeService.getStores();
        stores.forEach(store -> {
            if (automaticReplenishment.getStores().stream().noneMatch(storeConfig -> storeConfig.getStoreId().equals(store.getAoId()))) {
                AutomaticReplenishmentStore storeConfiguration = AutomaticReplenishmentStore.builder()
                    .automaticReplenishment(automaticReplenishment)
                    .storeId(store.getAoId())
                    .usageCategory(UsageCategory.LOW)
                    .averageWeeklyUsage(0)
                    .build();
                storeConfiguration = automaticReplenishmentStoreRepository.save(storeConfiguration);
                automaticReplenishment.getStores().add(storeConfiguration);
            }
        });
        return stores;
    }

    public AutomaticReplenishmentDetails updateAutomaticReplenishmentDetails(@NotNull final String itemNumber, @NotNull final AutomaticReplenishmentUpdate automaticReplenishmentUpdate) throws InputErrorException, InternalErrorException {
        final var automaticReplenishmentOptional = automaticReplenishmentRepository.findById(itemNumber);
        if (automaticReplenishmentOptional.isEmpty()) {
            throw new InputErrorException("Configuration not found for item number");
        }

        final var automaticReplenishment = automaticReplenishmentOptional.get();
        automaticReplenishmentMapper.updateAutomaticReplenishment(automaticReplenishment, automaticReplenishmentUpdate);
        automaticReplenishment.getStores().forEach(store -> automaticReplenishmentMapper.toAutomaticReplenishmentStore(store, automaticReplenishmentUpdate.getStores().stream()
            .filter(storeUpdate -> storeUpdate.getStoreId().equals(store.getStoreId())).findFirst().orElse(null)));

        automaticReplenishmentRepository.save(automaticReplenishment);

        return getAutomaticReplenishmentDetails(itemNumber).orElseThrow(() -> new InternalErrorException("Failed to load configuration for item number"));
    }

    public List<MinimumStockLevel> getMinimumStockLevels(final List<Integer> storeIds, final List<String> itemNumbers) {
        final var automaticReplenishmentItems = automaticReplenishmentStoreRepository.findAllByStoreIdsAndItemNumbers(storeIds, itemNumbers);

        return automaticReplenishmentItems.stream()
            .map(storeItem -> MinimumStockLevel.builder()
                .itemNumber(storeItem.getItemNumber())
                .storeId(storeItem.getStoreId())
                .minimum(getMinimumStock(storeItem))
                .build())
            .toList();
    }
}
