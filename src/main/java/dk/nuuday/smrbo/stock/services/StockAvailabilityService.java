package dk.nuuday.smrbo.stock.services;


import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.model.item.BulkItemAvailability;
import dk.nuuday.smrbo.stock.model.item.ItemAvailability;
import dk.nuuday.smrbo.stock.model.item.ItemReservations;
import dk.nuuday.smrbo.stock.model.stock.StockAvailability;
import dk.nuuday.smrbo.stock.model.stock.StoreItemSupply;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.ReservationItemRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.facade.IrisServiceFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Nullable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class StockAvailabilityService {
    private final IrisServiceFacade irisServiceFacade;
    private final ReservationItemRepository reservationItemRepository;
    private final StockItemRepository stockItemRepository;
    private final ItemDetailsRepository itemDetailsRepository;
    private static final int WAREHOUSE_ID = 1;

    public StockAvailability getStockAvailability(final Integer storeId, final String itemNumber) throws InputErrorException {


        final int localStoreCount = stockItemRepository.countStoreSupply(storeId, itemNumber);
        final int reservedCount = reservationItemRepository.countStoreReservations(storeId, itemNumber).orElse(0);
        final int outletStoreCount = stockItemRepository.countStoreSupplyOutlet(storeId, itemNumber);
        final int reservedCountOutlet = reservationItemRepository.countStoreReservationsOutlet(storeId, itemNumber).orElse(0);

        final int availableCount = localStoreCount - reservedCount;
        final int outletAvailableCount = outletStoreCount - reservedCountOutlet;

        final var item = irisServiceFacade.getIrisItemByItemNumber(itemNumber).orElse(null);
        String ean = itemDetailsRepository.findEanByItemNumber(itemNumber);

        if (item == null) {
            throw new InputErrorException("itemNumber " + itemNumber + " is not available for reservation");
        }
        return StockAvailability.builder()
            .storeId(storeId)
            .availableQty(availableCount)
            .reservedQty(reservedCount)
            .outletQty(outletAvailableCount)
            .itemNumber(itemNumber)
            .eanValue(ean)
            .itemDescription(item.getDescription())
            .build();
    }

    public StockAvailability getWarehouseStockAvailability(final String itemNumber) throws InputErrorException {
        String ean = itemDetailsRepository.findEanByItemNumber(itemNumber);
        final var itemOptional = irisServiceFacade.getStockItemByItemNumber(itemNumber);
        if (itemOptional.isPresent()) {
            final var item = itemOptional.get();
            var itemDetail = itemDetailsRepository.findFirstByItemNumber(itemNumber).orElse(null);


            int reservedCount = reservationItemRepository.countWarehouseReservations(WAREHOUSE_ID, itemNumber).orElse(0);
            int warehouseAvailabilityCount = item.getAvailableStockCount() - reservedCount;
            if (itemDetail != null && warehouseAvailabilityCount < 1 && itemDetail.getBackOrderAlwaysAllow() != null && itemDetail.getBackOrderAlwaysAllow()) {
                return StockAvailability.builder()
                    .warehouseId(WAREHOUSE_ID)
                    .availableQty(0)
                    .itemDescription(item.getDescription())
                    .itemNumber(itemNumber)
                    .eanValue(ean)
                    .availabilityDate(item.getAvailabilityDate())
                    .preBackOrderQty(100)
                    .preBackOrderDeliveryOption(itemDetail.getPreBackOrderDeliveryOption())
                    .build();
            }

            var preBackOrderQty = getPreBackOrderQty(itemDetail, reservedCount);

            if (warehouseAvailabilityCount < 1 && preBackOrderQty != null) {
                return StockAvailability.builder()
                    .warehouseId(WAREHOUSE_ID)
                    .availableQty(0)
                    .itemDescription(item.getDescription())
                    .itemNumber(itemNumber)
                    .eanValue(ean)
                    .availabilityDate(itemDetail.getBackOrderToDate())
                    .preBackOrderQty(preBackOrderQty)
                    .preBackOrderDeliveryOption(itemDetail.getPreBackOrderDeliveryOption())
                    .build();
            }

            return StockAvailability.builder()
                .warehouseId(WAREHOUSE_ID)
                .availableQty(Math.max(warehouseAvailabilityCount, 0))
                .reservedQty(reservedCount)
                .itemDescription(item.getDescription())
                .itemNumber(itemNumber)
                .eanValue(ean)
                .availabilityDate(warehouseAvailabilityCount < 1 ? item.getAvailabilityDate() : null)
                .build();
        }
        throw new InputErrorException("itemNumber " + itemNumber + " is not available for reservation");
    }

    public List<BulkItemAvailability> getWarehouseStockAvailabilities(final List<String> itemNumberList) {
        final var itemAvailability = irisServiceFacade.getItemAvailability(itemNumberList);
        final var bulkItemAvailabilities = new ArrayList<BulkItemAvailability>();

        final var warehouseReservations = reservationItemRepository.countWarehouseReservations(WAREHOUSE_ID, itemNumberList);
        final var itemReservations = warehouseReservations.stream()
            .collect(Collectors.toMap(ItemReservations::getItemNumber, ItemReservations::getReservations));
        for (var itemNumber : itemNumberList) {
            var itemOptional = itemAvailability.stream().filter(it -> it.getItemNumber().equals(itemNumber)).findFirst();
            int availableStockCount = 0;
            if (itemOptional.isPresent()) {
                availableStockCount = itemOptional.get().getAvailableStockCount();
            }
            var reservedCount = itemReservations.getOrDefault(itemNumber, 0);
            var itemDetail = itemDetailsRepository.findFirstByItemNumber(itemNumber).orElse(null);
            String ean = itemDetailsRepository.findEanByItemNumber(itemNumber);
            var preBackOrderQty = getPreBackOrderQty(itemDetail, reservedCount);
            LocalDate availabilityDate = null;
            int warehouseAvailabilityCount = availableStockCount - reservedCount;
            if (itemDetail != null && warehouseAvailabilityCount < 1 && itemDetail.getBackOrderAlwaysAllow() != null && itemDetail.getBackOrderAlwaysAllow()) {
                final var irisStock = irisServiceFacade.getStockItemByItemNumber(itemNumber);
                if (irisStock.isPresent()) {
                    availabilityDate = irisStock.get().getAvailabilityDate();
                }
                bulkItemAvailabilities.add(BulkItemAvailability.builder()
                        .warehouses(List.of(ItemAvailability.builder()
                        .availableQty(0)
                        .warehouseId(WAREHOUSE_ID)
                        .preBackOrderQty(100)
                        .availabilityDate(availabilityDate)
                        .preBackOrderDeliveryOption(itemDetail.getPreBackOrderDeliveryOption())
                        .build()))
                    .itemNumber(itemNumber)
                    .eanValue(ean)
                    .build());
            } else if (warehouseAvailabilityCount < 1 && preBackOrderQty != null) {
                bulkItemAvailabilities.add(BulkItemAvailability.builder()
                        .warehouses(List.of(ItemAvailability.builder()
                        .availableQty(0)
                        .warehouseId(WAREHOUSE_ID)
                        .availabilityDate(itemDetail.getBackOrderToDate())
                        .preBackOrderQty(preBackOrderQty)
                        .preBackOrderDeliveryOption(itemDetail.getPreBackOrderDeliveryOption())
                        .build()))
                    .itemNumber(itemNumber)
                    .eanValue(ean)
                    .build());
            } else if (warehouseAvailabilityCount > 0) {
                bulkItemAvailabilities.add(BulkItemAvailability.builder()
                    .warehouses(List.of(ItemAvailability.builder()
                        .availableQty(warehouseAvailabilityCount)
                        .warehouseId(WAREHOUSE_ID)
                        .build()))
                    .itemNumber(itemNumber)
                    .eanValue(ean)
                    .build());
            }
        }
        return bulkItemAvailabilities;
    }

    public List<BulkItemAvailability> getStoreStockAvailabilities(final Integer storeId, final List<String> itemNumberList) {
        List<StoreItemSupply> storeItemSupplies = stockItemRepository.countStoreSupply(storeId, itemNumberList);
        List<StoreItemSupply> outletStoreItemSupplies = stockItemRepository.countStoreSupplyOutlet(storeId, itemNumberList);

        final var bulkItemAvailabilities = new ArrayList<BulkItemAvailability>();

        final var storeItemReservations = reservationItemRepository.countStoreReservations(storeId, itemNumberList);
        final var storeItemReservationsOutlet = reservationItemRepository.countStoreReservationsOutlet(storeId, itemNumberList);

        final var itemReservations = storeItemReservations.stream()
            .collect(Collectors.toMap(e -> e.getStoreId() + "-" + e.getItemNumber(), ItemReservations::getReservations));
        final var itemReservationsOutlet = storeItemReservationsOutlet.stream()
            .collect(Collectors.toMap(e -> e.getStoreId() + "-" + e.getItemNumber(), ItemReservations::getReservations));

        Map<String, StoreItemSupply> storeSupplyMap = storeItemSupplies.stream()
            .collect(Collectors.toMap(StoreItemSupply::getItemNumber, supply -> supply));
        Map<String, StoreItemSupply> outletSupplyMap = outletStoreItemSupplies.stream()
            .collect(Collectors.toMap(StoreItemSupply::getItemNumber, supply -> supply));

        for (String itemNumber : itemNumberList) {
            StoreItemSupply storeSupply = storeSupplyMap.get(itemNumber);
            StoreItemSupply outletSupply = outletSupplyMap.get(itemNumber);

            var reservedCount = itemReservations.getOrDefault(storeId + "-" + itemNumber, 0);
            var reservedCountOutlet = itemReservationsOutlet.getOrDefault(storeId + "-" + itemNumber, 0);

            int availableCount = storeSupply != null ? storeSupply.getSupplyCount() - reservedCount : 0;
            int availableCountOutlet = outletSupply != null ? outletSupply.getSupplyCount() - reservedCountOutlet : 0;
            String ean = itemDetailsRepository.findEanByItemNumber(itemNumber);

            if (availableCount > 0 || availableCountOutlet > 0) {
                var availability = ItemAvailability.builder()
                    .availableQty(availableCount)
                    .outletQty(availableCountOutlet)
                    .storeId(storeId)
                    .build();

                bulkItemAvailabilities.add(BulkItemAvailability.builder()
                    .stores(List.of(availability))
                    .itemNumber(itemNumber)
                    .eanValue(ean)
                    .build());
            }
        }

        return bulkItemAvailabilities;
    }

    public List<BulkItemAvailability> getStoreStockAvailabilities(final List<String> itemNumberList) {

        final var storeItemSupplies = stockItemRepository.countStoreSupply(itemNumberList);
        final var storeOutletItemSupplies = stockItemRepository.countStoreSupplyForOutlet(itemNumberList);
        final var storeItemReservations = reservationItemRepository.countStoreReservations(itemNumberList);
        final var storeItemReservationsOutlet = reservationItemRepository.countStoreReservationsOutlet(itemNumberList);

        final var itemReservations = storeItemReservations.stream()
            .collect(Collectors.toMap(e -> e.getStoreId() + "-" + e.getItemNumber(), ItemReservations::getReservations));
        final var itemReservationsOutlet = storeItemReservationsOutlet.stream()
            .collect(Collectors.toMap(e -> e.getStoreId() + "-" + e.getItemNumber(), ItemReservations::getReservations));

        final Map<String, Integer> storeSupplies = storeItemSupplies.stream()
            .collect(Collectors.toMap(
                s -> s.getStoreId() + "-" + s.getItemNumber(),
                StoreItemSupply::getSupplyCount,
                Integer::sum));

        final Map<String, Integer> outletSupplies = storeOutletItemSupplies.stream()
            .collect(Collectors.toMap(
                s -> s.getStoreId() + "-" + s.getItemNumber(),
                StoreItemSupply::getSupplyCount,
                Integer::sum));

        final var resultList = new ArrayList<BulkItemAvailability>();

        for (String itemNumber : itemNumberList) {
            final List<ItemAvailability> storeAvailability = new ArrayList<>();

            for (var storeId : getUniqueStoreIds(storeItemSupplies, storeOutletItemSupplies)) {
                var key = storeId + "-" + itemNumber;

                int reservedCount = itemReservations.getOrDefault(key, 0);
                int availableCount = storeSupplies.getOrDefault(key, 0) - reservedCount;

                int reservedCountOutlet = itemReservationsOutlet.getOrDefault(key, 0);
                int availableCountOutlet = outletSupplies.getOrDefault(key, 0) - reservedCountOutlet;

                if (availableCount > 0 || availableCountOutlet > 0) {
                    storeAvailability.add(ItemAvailability.builder()
                        .storeId(storeId)
                        .availableQty(Math.max(availableCount, 0))
                        .outletQty(Math.max(availableCountOutlet, 0))
                        .build());
                }
            }

            if (!storeAvailability.isEmpty()) {
                String ean = itemDetailsRepository.findEanByItemNumber(itemNumber);
                resultList.add(BulkItemAvailability.builder()
                    .stores(storeAvailability)
                    .itemNumber(itemNumber)
                    .eanValue(ean)
                    .build());
            }
        }

        return resultList;
    }

    private Set<Integer> getUniqueStoreIds(List<StoreItemSupply> storeSupplies, List<StoreItemSupply> outletSupplies) {
        Set<Integer> storeIds = new HashSet<>();
        storeSupplies.forEach(s -> storeIds.add(s.getStoreId()));
        outletSupplies.forEach(s -> storeIds.add(s.getStoreId()));
        return storeIds;
    }

    @Nullable
    private Integer getPreBackOrderQty(final ItemDetail itemDetail, final int reservedCount) {
        if (itemDetail != null && itemDetail.isBackOrderActive()) {

            final int preOrderedCount = itemDetail.getBackOrderReserveCount() != null ? itemDetail.getBackOrderReserveCount() : 0;

            return itemDetail.getBackOrderMaxCount() - preOrderedCount - reservedCount;
        }
        return null;
    }
}
