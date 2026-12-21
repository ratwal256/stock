package dk.nuuday.smrbo.stock.handlers;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.model.item.BulkItemAvailability;
import dk.nuuday.smrbo.stock.model.stock.BulkStockAvailabilityRequest;
import dk.nuuday.smrbo.stock.model.stock.BulkStockAvailabilityResponse;
import dk.nuuday.smrbo.stock.services.StockAvailabilityService;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Component
@RequiredArgsConstructor
@Slf4j
public class ItemAvailabilityHandler {
    private static final int IRIS_WAREHOUSE_ID = 1;
    private final StockAvailabilityService availabilityService;

    @Observed
    public BulkStockAvailabilityResponse handleRequest(final BulkStockAvailabilityRequest bulkRequest, final String tracingId) {
        final List<BulkItemAvailability> bulkItemAvailabilityList = new ArrayList<>();

        var request = bulkRequest.getStockItems();

        if (request.getStoreId() != null) {
            log.info("Getting availability from store id {}", request.getStoreId());
            bulkItemAvailabilityList.addAll(availabilityService.getStoreStockAvailabilities(request.getStoreId(), request.getItemNumber()));
        }

        if (request.getWarehouseId() != null && request.getWarehouseId() == IRIS_WAREHOUSE_ID) {
            log.info("Getting availability from warehouse id {}", request.getWarehouseId());
            bulkItemAvailabilityList.addAll(availabilityService.getWarehouseStockAvailabilities(request.getItemNumber()));
        }

        if (request.getWarehouseId() == null && request.getStoreId() == null) {
            log.info("Getting availability from all stores and warehouse for {}", request.getItemNumber());
            bulkItemAvailabilityList.addAll(availabilityService.getWarehouseStockAvailabilities(request.getItemNumber()));
            bulkItemAvailabilityList.addAll(availabilityService.getStoreStockAvailabilities(request.getItemNumber()));
        }

        return BulkStockAvailabilityResponse.builder()
            .itemsAvailabilities(mergeAvailabilityLists(bulkItemAvailabilityList))
            .message(getMessage(bulkItemAvailabilityList))
            .result(Result.SUCCESS)
            .trackingId(tracingId)
            .build();
    }

    private List<BulkItemAvailability> mergeAvailabilityLists(final List<BulkItemAvailability> bulkItemAvailabilities) {

        final Map<String, BulkItemAvailability> availabilityMapByItemNumber = new TreeMap<>();

        for (final var availability : bulkItemAvailabilities) {
            var existing = availabilityMapByItemNumber.get(availability.getItemNumber());
            if (existing != null) {
                if (existing.getWarehouses() == null && availability.getWarehouses() != null) {
                    existing.setWarehouses(availability.getWarehouses());
                }
                if (existing.getStores() == null && availability.getStores() != null) {
                    existing.setStores(availability.getStores());
                }
            } else {
                availabilityMapByItemNumber.put(availability.getItemNumber(), availability);
            }
        }
        return new ArrayList<>(availabilityMapByItemNumber.values());
    }

    private String getMessage(final List<BulkItemAvailability> bulkItemAvailabilities) {
        if (!bulkItemAvailabilities.isEmpty()) {
            return "Returning stock availability";
        }
        return "None of the provided items are available.";
    }
}
