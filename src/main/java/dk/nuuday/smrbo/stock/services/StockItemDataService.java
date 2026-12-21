package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.model.stock.StockItemDataResponse;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.annotation.Nullable;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class StockItemDataService {
    private final Tracer tracer;
    private final StockItemRepository stockItemRepository;

    public StockItemDataResponse getStockDataItems(@Nullable Integer storeId, @NotNull Integer page, @NotNull Integer size) {

        final var pageable = PageRequest.of(page, size);

        var pageResult = stockItemRepository.getStockDataItems(storeId, pageable);

        log.info("Returning stock data items: {} items of total {}", pageResult.getContent().size(), pageResult.getTotalElements());

        return StockItemDataResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Returning stock data items")
            .items(pageResult.getContent())
            .pageNumber(pageResult.getNumber())
            .totalNumberOfPages(pageResult.getTotalPages())
            .totalNumberOfItems(pageResult.getTotalElements())
            .build();
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }

}
