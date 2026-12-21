package dk.nuuday.smrbo.stock.controllers;

import dk.nuuday.smrbo.events.stock.DeviceReturnStatusNotification;
import dk.nuuday.smrbo.platform.rest.validation.ErrorResponse;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.handlers.ItemAvailabilityHandler;
import dk.nuuday.smrbo.stock.handlers.ReturnItemRequestHandler;
import dk.nuuday.smrbo.stock.model.event.MissingEventIdList;
import dk.nuuday.smrbo.stock.model.item.RemoveItemsRequest;
import dk.nuuday.smrbo.stock.model.item.RemoveItemsResponse;
import dk.nuuday.smrbo.stock.model.reservation.CancelReservationResponse;
import dk.nuuday.smrbo.stock.model.reservation.CreateHardReservationRequest;
import dk.nuuday.smrbo.stock.model.reservation.CreateSoftReservationRequest;
import dk.nuuday.smrbo.stock.model.reservation.RefreshSoftReservationRequest;
import dk.nuuday.smrbo.stock.model.reservation.ReservationStatus;
import dk.nuuday.smrbo.stock.model.returns.CancelReturnItemsResponse;
import dk.nuuday.smrbo.stock.model.returns.Item;
import dk.nuuday.smrbo.stock.model.returns.ItemReturnEnums;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsRequest;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsResponse;
import dk.nuuday.smrbo.stock.model.stock.BulkStockAvailabilityRequest;
import dk.nuuday.smrbo.stock.model.stock.BulkStockAvailabilityResponse;
import dk.nuuday.smrbo.stock.model.stock.StockAvailability;
import dk.nuuday.smrbo.stock.model.stock.StockAvailabilityResponse;
import dk.nuuday.smrbo.stock.model.stock.StockReservationResponse;
import dk.nuuday.smrbo.stock.services.MessagesService;
import dk.nuuday.smrbo.stock.services.ReservationService;
import dk.nuuday.smrbo.stock.services.ReturnItemService;
import dk.nuuday.smrbo.stock.services.StockAvailabilityService;
import dk.nuuday.smrbo.stock.services.StockItemService;
import dk.nuuday.smrbo.stock.services.StockRemoveService;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Slf4j
@Tag(name = "Stock")
@RequestMapping(path = {"/v1"})
@RequiredArgsConstructor
@Validated
public class StockController {
    public static final String RESERVATIONS_SUCCESSFUL = "reservations.successful";
    private final StockAvailabilityService service;
    private final ReservationService reservationService;
    private final StockRemoveService stockRemoveService;
    private final ItemAvailabilityHandler availabilityHandler;
    private final ReturnItemRequestHandler returnItemRequestHandler;
    private final ReturnItemService itemReturnService;
    private final Tracer tracer;
    private final MessagesService messages;
    private final StockItemService stockItemService;

    @GetMapping(path = "/availability", produces = "application/json")
    @Operation(summary = "Get stock availability for specific item number in a specific outlet or warehouse", operationId = "getStockAvailability")
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = StockAvailabilityResponse.class)))
    public StockAvailabilityResponse getStockAvailability(@Parameter(description = "Id of a specific store", example = "7858")
                                                          @RequestParam(required = false) final Integer storeId,
                                                          @Parameter(description = "Id of a warehouse", example = "1")
                                                          @RequestParam(required = false) final Integer warehouseId,
                                                          @Parameter(description = "The item number to get availability for.", required = true, example = "600631")
                                                          @RequestParam @NotEmpty final String itemNumber) throws InputErrorException {

        log.info(">>> getStockAvailabilityInOutlet itemNumber {} storeId {}", itemNumber, storeId);

        if (storeId != null) {
            final StockAvailability availability = service.getStockAvailability(storeId, itemNumber);

            log.info("<<< getStockAvailabilityInOutlet returning {}", availability);
            return StockAvailabilityResponse.builder()
                .trackingId(getTrackingId())
                .message("Returning stock availability")
                .result(Result.SUCCESS)
                .itemsAvailabilities(availability)
                .build();

        } else if (warehouseId != null) {
            final StockAvailability availability = service.getWarehouseStockAvailability(itemNumber);

            log.info("<<< getStockAvailabilityInOutlet returning {}", availability);
            return StockAvailabilityResponse.builder()
                .trackingId(getTrackingId())
                .message("Returning stock availability for warehouse")
                .result(Result.SUCCESS)
                .itemsAvailabilities(availability)
                .build();
        }

        throw new InputErrorException("storeId or warehouseId is required");
    }

    @PostMapping(path = "/bulk-availability", produces = "application/json")
    @Operation(summary = "Get bulk stock availability in all outlets for a list of item numbers", operationId = "getStockItemAvailabilityBulk")
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = BulkStockAvailabilityResponse.class)))
    public BulkStockAvailabilityResponse getStockItemAvailabilityBulk(@Parameter(description = "List of item numbers to get availability for", required = true)
                                                                      @RequestBody @Valid final BulkStockAvailabilityRequest request) {

        log.info(">>> getStockItemAvailabilityBulk request {}", request);

        final var bulkStockAvailabilityResponse = availabilityHandler.handleRequest(request, getTrackingId());

        log.info("<<< getStockItemAvailabilityBulk returning availability for {} items", bulkStockAvailabilityResponse.getItemsAvailabilities().size());

        log.info("<<< getStockItemAvailabilityBulk returning {}", bulkStockAvailabilityResponse);

        return bulkStockAvailabilityResponse;
    }

    @PostMapping(path = "/soft-reservation", produces = "application/json")
    @Operation(summary = "Create a soft reservation for a given list of items", operationId = "createSoftReservation")
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = StockReservationResponse.class)))
    public StockReservationResponse createSoftReservation(@Parameter(description = "List of items to reserve", required = true)
                                                          @RequestBody @Valid final CreateSoftReservationRequest request) throws InputErrorException {

        final ReservationStatus softReservation = reservationService.createSoftReservation(request);

        final StockReservationResponse response = StockReservationResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message(messages.get(RESERVATIONS_SUCCESSFUL))
            .reservationStatus(softReservation)
            .build();

        log.info("<<< createSoftReservation returning {}", response);
        return response;
    }

    @PostMapping(path = "/soft-reservation/refresh", produces = "application/json")
    @Operation(summary = "Set new expire time on soft reservations", operationId = "refreshSoftReservation")
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = StockReservationResponse.class)))
    public StockReservationResponse refreshSoftReservation(@Parameter(description = "Reference and new expire time", required = true)
                                                           @RequestBody @Valid final RefreshSoftReservationRequest request) throws InputErrorException {

        final ReservationStatus softReservation = reservationService.refreshSoftReservation(request);

        StockReservationResponse response = StockReservationResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message(messages.get(RESERVATIONS_SUCCESSFUL))
            .reservationStatus(softReservation)
            .build();

        log.info("<<< refreshSoftReservation returning {}", response);

        return response;
    }

    @PostMapping(path = "/hard-reservation", produces = "application/json")
    @Operation(summary = "Create a hard reservation for a given list of items", operationId = "createHardReservation")
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = StockReservationResponse.class)))
    public StockReservationResponse createHardReservation(@Parameter(description = "List of items to reserve", required = true)
                                                          @RequestBody @Valid final CreateHardReservationRequest request) throws InputErrorException {

        final ReservationStatus hardReservation = reservationService.createHardReservation(request);

        final StockReservationResponse response = StockReservationResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message(messages.get(RESERVATIONS_SUCCESSFUL))
            .reservationStatus(hardReservation)
            .build();

        log.info("<<< createHardReservation returning {}", response);

        return response;
    }

    @DeleteMapping(path = "/cancel-reservation", produces = "application/json")
    @Operation(summary = "Cancel a reservation by id or reference", operationId = "cancelReservation")
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = CancelReservationResponse.class)))
    public CancelReservationResponse cancelReservation(@Parameter(description = "The root reservation")
                                                       @RequestParam(name = "rootReference", required = false) final String rootReference,
                                                       @Parameter(description = "The reference for a reservation item")
                                                       @RequestParam(name = "reference", required = false) final String reference) throws InputErrorException {

        final CancelReservationResponse response = reservationService.cancelReservation(rootReference, reference, getTrackingId());

        log.info("<<< cancelReservation returning {}", response);

        return response;
    }

    @GetMapping(path = "/reservation/{rootReference}", produces = "application/json")
    @Operation(summary = "Get reservation status", operationId = "getReservationStatus")
    @ApiResponse(responseCode = "400", description = "If reservation is not found", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = StockReservationResponse.class)))
    public StockReservationResponse getReservationStatus(@Parameter(description = "The root reference", required = true)
                                                         @PathVariable(name = "rootReference") final String rootReference) throws InputErrorException {

        final ReservationStatus softReservation = reservationService.getReservationStatus(rootReference);

        final StockReservationResponse response = StockReservationResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Returning reservation status")
            .reservationStatus(softReservation)
            .build();

        log.info("<<< getReservationStatus returning {}", response);

        return response;
    }

    @DeleteMapping(path = "/stock-item", produces = "application/json")
    @Operation(summary = "Remove the item from Stock, this is done once the item has been collected.", operationId = "removeItemsFromStock")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = RemoveItemsResponse.class)))
    public RemoveItemsResponse removeItemsFromStock(@Parameter(description = "List of items to remove", required = true)
                                                    @RequestBody @Valid final RemoveItemsRequest request) throws InputErrorException, InternalErrorException {

        final RemoveItemsResponse response = stockRemoveService.removeStockItem(request, getTrackingId());

        log.info("<<< removeItemsFromStock returning {}", response);

        return response;
    }

    @PostMapping(path = "/return-item", produces = "application/json")
    @Operation(summary = "This API is used to send device return at the store or warehouse", operationId = "returnItem")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = ReturnItemsResponse.class)))
    public ReturnItemsResponse itemsReturn(@Parameter(description = "List of items to return", required = true)
                                           @RequestBody @Valid final ReturnItemsRequest request) throws InputErrorException, InternalErrorException {

        log.info(">>> Received return request: {}", request);
        if (request.getReturnStatus() == ItemReturnEnums.ReturnStatus.REJECTED) {
            log.info("Invalid input, EquipmentType: {} ReturnStatus:{}", request.getEquipmentType(), request.getReturnStatus());
            throw new InputErrorException("Invalid input, EquipmentType: " + request.getEquipmentType() + " ReturnStatus:" + request.getReturnStatus());
        }
        if (request.getItems() != null) {
            for (Item item : request.getItems()) {
                ItemReturnEnums.ReturnStatus itemReturnStatus = item.getReturnStatus();
                if (itemReturnStatus == ItemReturnEnums.ReturnStatus.REJECTED) {
                    log.info("Invalid input for item, ItemNumber: {} ReturnStatus:{}", item.getItemNumber(), itemReturnStatus);
                    throw new InputErrorException("Invalid input, ItemNumber: " + item.getItemNumber() + " ReturnStatus:" + itemReturnStatus);
                }
            }

        }

        final var response = returnItemRequestHandler.returnItemHandler(request);
        response.setTrackingId(getTrackingId());
        log.info("<<< itemsReturn returning {}, message: {}, items: {}", response.getResult(), response.getMessage(), response.getItems());
        return response;
    }

    @DeleteMapping(path = "/cancel-return-request", produces = "application/json")
    @Operation(summary = "This API is used to cancel device return at the store or warehouse", operationId = "cancelReturnRequest")
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = CancelReturnItemsResponse.class)))
    public CancelReturnItemsResponse cancelReturnRequest(@Parameter(description = "The root reference")
                                                       @RequestParam(name = "rootReference", required = false) final String rootReference,
                                                         @Parameter(description = "The reference for a reservation item")
                                                       @RequestParam(name = "reference", required = false) final String reference) throws InputErrorException {

        log.info("<<< cancelReturnRequest  controller");

        final CancelReturnItemsResponse response = itemReturnService.cancelReturnItemRequest(rootReference, reference, getTrackingId());

        log.info("<<< cancelReturnRequest returning {}", response);

        return response;
    }

    @PostMapping(path = "/retryReturnCallback" ,produces = "application/json")
    @Operation(summary = "retryReturnCallback API ", operationId = "retryReturnCallback")
    public void retryReturnCallback (@Parameter(description = "The Return References of item ")
                                                            @RequestBody @Valid final List<String> returnRefrencesList) throws InputErrorException {

        log.info(">>> retryReturnCallback {}", returnRefrencesList);

        itemReturnService.retryReturnCallback(returnRefrencesList);

        log.info("<<< retryReturnCallback");


    }

    @PostMapping(path = "/stock/add-missing-events", produces = "application/json")
    @Operation(summary = "Add missing events from stock event to accounting events", operationId = "addMissingEvents")
    @ApiResponse(responseCode = "500", description = "Internal Server Error", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(array = @ArraySchema(schema = @Schema(implementation = String.class))))
    public List<String> addMissingEvents(@Parameter(description = "List of stock missing event id's", required = true)
                                           @RequestBody @Valid final MissingEventIdList missingEventIdList) throws InputErrorException, InternalErrorException {

        log.info(">>> Received request for missing events : {}", missingEventIdList);

        return stockItemService.insertMissingEventToAccount(missingEventIdList);
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }
}
