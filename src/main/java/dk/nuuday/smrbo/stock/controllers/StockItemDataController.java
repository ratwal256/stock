package dk.nuuday.smrbo.stock.controllers;

import dk.nuuday.smrbo.stock.model.stock.StockItemDataResponse;
import dk.nuuday.smrbo.stock.services.StockItemDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "StockItemData")
@RequestMapping(path = {"/v1/stock-items"})
@Slf4j
@RequiredArgsConstructor
public class StockItemDataController {
    private final StockItemDataService service;

    @GetMapping(produces = "application/json")
    @Operation(summary = "Get all details about stock data", operationId = "getStockDataItems")
    public ResponseEntity<StockItemDataResponse> getStockDataItems(@Parameter(description = "Filter by store id", example = "7878")
                                                                   @RequestParam(required = false) final Integer storeId,
                                                                   @Parameter(description = "Page number ", required = true, example = "0")
                                                                   @RequestParam final Integer page,
                                                                   @Parameter(description = "Page size", required = true, example = "100")
                                                                   @RequestParam final Integer size) {

        log.info("Getting stock data items for storeId: {}, page: {}, size: {}", storeId, page, size);

        return ResponseEntity.ok(service.getStockDataItems(storeId, page, size));
    }

}
