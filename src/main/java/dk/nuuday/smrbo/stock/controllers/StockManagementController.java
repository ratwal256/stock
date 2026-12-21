package dk.nuuday.smrbo.stock.controllers;

import dk.nuuday.smrbo.platform.rest.validation.ErrorResponse;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AddItemRequest;
import dk.nuuday.smrbo.stock.model.item.AddItemResponse;
import dk.nuuday.smrbo.stock.model.item.AddNonSerialItemRequest;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.RemoveItemsResponse;
import dk.nuuday.smrbo.stock.model.item.UpdateItemRequest;
import dk.nuuday.smrbo.stock.model.item.UpdateItemResponse;
import dk.nuuday.smrbo.stock.model.item.UpdateSerialItemRequest;
import dk.nuuday.smrbo.stock.model.item.UpdateStatusNonSerialItemRequest;
import dk.nuuday.smrbo.stock.model.item.VisitationItemResponse;
import dk.nuuday.smrbo.stock.model.returns.ItemReturnEnums;
import dk.nuuday.smrbo.stock.model.store.UpdateStoreStatusResponse;
import dk.nuuday.smrbo.stock.services.NonSerialStockAddService;
import dk.nuuday.smrbo.stock.services.NonSerialStockUpdateService;
import dk.nuuday.smrbo.stock.services.StockAddService;
import dk.nuuday.smrbo.stock.services.StockRemoveService;
import dk.nuuday.smrbo.stock.services.StockReportService;
import dk.nuuday.smrbo.stock.services.StockUpdateService;
import dk.nuuday.smrbo.stock.services.StoreItemService;
import dk.nuuday.smrbo.stock.services.VisitationService;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import dk.nuuday.smrbo.stock.model.store.StoreStatus;

import java.util.List;

@RestController
@Tag(name = "StockManagement")
@RequestMapping(path = {"/v1/management"})
@Slf4j
@RequiredArgsConstructor
public class StockManagementController {

    private final StockAddService stockAddService;
    private final NonSerialStockAddService nonSerialStockAddService;
    private final StockUpdateService stockUpdateService;
    private final StockRemoveService stockRemoveService;
    private final NonSerialStockUpdateService nonSerialStockUpdateService;
    private final VisitationService visitationService;
    private final StockReportService stockReportService;
    private final StoreItemService storeItemService;
    private final Tracer tracer;

    @PostMapping(path = "/stock-item", produces = "application/json")
    @Operation(summary = "Add a new item to the local stock of a store", operationId = "addToStock")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = AddItemResponse.class)))
    public ResponseEntity<AddItemResponse> addToStock(@Parameter(description = "Details about the item to add to stock", required = true)
                                                      @RequestBody @Valid final AddItemRequest request) throws InputErrorException, InternalErrorException {
        log.info(">>> addToStock, request {}", request);
        var addItemResponse = stockAddService.addStockItem(request, getTrackingId());
        log.info("<<< addToStock");
        return ResponseEntity.ok(addItemResponse);
    }

    @PostMapping(path = "/stock-item-non-serial", produces = "application/json")
    @Operation(summary = "Add a new non serial items to the local stock of a store", operationId = "addToStockNonSerial")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = AddItemResponse.class)))
    public ResponseEntity<AddItemResponse> addToStockNonSerial(@Parameter(description = "Details about the non serial item to add to stock", required = true)
                                                               @RequestBody @Valid final AddNonSerialItemRequest request) throws InputErrorException, InternalErrorException {
        log.info(">>> addToStockNonSerial, request {}", request);
        var addItemResponse = nonSerialStockAddService.addStockItem(request, getTrackingId());
        log.info("<<< addToStockNonSerial");
        return ResponseEntity.ok(addItemResponse);
    }

    @PutMapping(path = "/stock-item/status/serial", produces = "application/json")
    @Operation(summary = "Change the status of serialized item,", operationId = "updateSerialStatus")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = UpdateItemResponse.class)))
    public ResponseEntity<UpdateItemResponse> updateSerialStatus(@RequestBody @Valid final UpdateSerialItemRequest request) throws InputErrorException, InternalErrorException {
        log.info(">>> updateSerialStatus, request {}", request);
        var updateItemResponse = stockUpdateService.updateSerialStatus(request, getTrackingId());
        log.info("<<< updateSerialStatus");
        return ResponseEntity.ok(updateItemResponse);
    }

    @PutMapping(path = "/stock-item/status/non-serial", produces = "application/json")
    @Operation(summary = "Change the status of non serialized item,", operationId = "updateNonSerialStatus")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = UpdateItemResponse.class)))
    public ResponseEntity<UpdateItemResponse> updateNonSerialStatus(@RequestBody @Valid final UpdateStatusNonSerialItemRequest request) throws InputErrorException, InternalErrorException {
        log.info(">>> updateNonSerialStatus, request {} ", request);
        var updateItemResponse = nonSerialStockUpdateService.updateNonSerialStatus(request, getTrackingId());
        log.info("<<< updateNonSerialStatus");
        return ResponseEntity.ok(updateItemResponse);
    }

    @PutMapping(path = "/stock-item/visitation", produces = "application/json")
    @Operation(summary = "When an item looks suspicious in any way, it should be possible to manually mark it for visitation", operationId = "itemMarkedForVisitation")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = UpdateItemResponse.class)))
    public ResponseEntity<UpdateItemResponse> itemMarkedForVisitation(@RequestBody @Valid final UpdateItemRequest request) throws InputErrorException, InternalErrorException {
        log.info(">>> itemMarkedForVisitation, request {}", request);
        var updateItemResponse = stockUpdateService.itemMarkedForVisitation(request, getTrackingId());
        log.info("<<< itemMarkedForVisitation");
        return ResponseEntity.ok(updateItemResponse);
    }

    @DeleteMapping(path = "/stock-item/itemNumber", produces = "application/json")
    @Operation(summary = "Remove an item from the local stock of a store", operationId = "removeFromStockByItemNumber")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = RemoveItemsResponse.class)))
    public ResponseEntity<RemoveItemsResponse> removeFromStockByItemNumber(@Parameter(description = "The item number of the item to remove from stock", required = true)
                                                                           @RequestParam(name = "itemNumber") final String itemNumber,
                                                                           @RequestParam(name = "storeId") final Integer storeId,
                                                                           @RequestParam(name = "status") final StatusType status,
                                                                           @RequestParam(name = "reason") final String reason,
                                                                           @RequestParam(name = "eventType") final ItemEventType eventType) throws InputErrorException, InternalErrorException {
        log.info(">>> removeFromStockByItemNumber itemNumber {} storeId {} status {}  reason {} eventType{}", itemNumber, storeId, status, reason, eventType);
        final var response = stockRemoveService.removeStockItemByItemNumber(itemNumber, storeId, status, reason, eventType);
        response.setTrackingId(getTrackingId());
        log.info("<<< removeFromStockByItemNumber");
        return ResponseEntity.ok(response);
    }

    @GetMapping(path = "/stock-item/list-visitation", produces = "application/json")
    @Operation(summary = "List all items that marked visitation.", operationId = "listVisitationItems")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = VisitationItemResponse.class)))
    public ResponseEntity<VisitationItemResponse> listVisitationItems(
        @Parameter(description = "Reason of visitation to filter on")
        @RequestParam(required = false) final ItemReturnEnums.ReturnReason reason,
        @Parameter(description = "Optional store id to filter on.", example = "7859")
        @RequestParam(required = false) final Integer storeId,
        @Parameter(description = "full text search by itemNumber or name (description)", example = "602152")
        @RequestParam(required = false) final String searchInput,
        @Parameter(description = "page number to filter on", example = "0")
        @RequestParam @NotNull final Integer page,
        @Parameter(description = "page size to filter on", example = "10")
        @RequestParam @Min(1) @Max(100) final Integer size
    ) throws InternalErrorException {
        log.info(">>> listVisitationItems reason {} storeId {}", reason, storeId);
        var visitationItemResponse = visitationService.listVisitation(storeId, reason, searchInput, page, size, getTrackingId());
        log.info("<<< listVisitationItems");
        return ResponseEntity.ok(visitationItemResponse);
    }

    @GetMapping("/send")
    public ResponseEntity<String> sendReport(
        @RequestParam("reportType") String reportType,
        @RequestParam("emails") List<String> emails) {

        log.info("Stock report requested: type={}, emails={}", reportType, emails);

        stockReportService.generateAndSendReportAsync(reportType, emails);
        return ResponseEntity.ok("Stock report generation started. You will receive an email when ready.");
    }

    @PutMapping(path = "/store/status", produces = "application/json")
    @Operation(summary = "Update store status (open/closed)", operationId = "updateStoreStatus")
    @ApiResponse(responseCode = "500", description = "Internal Server Error",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request",
        content = @Content(schema = @Schema(implementation = UpdateStoreStatusResponse.class)))
    public ResponseEntity<UpdateStoreStatusResponse> updateStoreStatus(
        @RequestParam @NotNull final Integer storeId,
        @RequestParam @NotNull final StoreStatus status)
        throws InputErrorException {

        log.info(">>> updateStoreStatus, storeId {}, status {}", storeId, status);

        var response = storeItemService.updateStoreStatus(
            storeId, status, getTrackingId());

        log.info("<<< updateStoreStatus");

        return ResponseEntity.ok(response);
    }
    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }
}
