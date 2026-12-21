package dk.nuuday.smrbo.stock.controllers;

import dk.nuuday.smrbo.platform.rest.validation.ErrorResponse;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.stock.model.item.ShipmentItemStatus;
import dk.nuuday.smrbo.stock.model.reservations.HandleCancelReservationResponse;
import dk.nuuday.smrbo.stock.model.reservations.ListReservationsResponse;
import dk.nuuday.smrbo.stock.model.reservations.PrepareReservationResponse;
import dk.nuuday.smrbo.stock.model.reservations.StorePickupOrder;
import dk.nuuday.smrbo.stock.services.StorePickupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@Tag(name = "Reservations")
@RequestMapping(path = {"/v1/reservations"})
@Slf4j
@RequiredArgsConstructor
@Validated
public class ReservationsController {

    private final StorePickupService storePickupService;

    @GetMapping(produces = "application/json")
    @Operation(summary = "List all reservations matching the given criteria", operationId = "listReservations")
    public ResponseEntity<ListReservationsResponse> listReservations(
        @Parameter(description = "Store id to filter on", example = "7859")
        @RequestParam(required = false) final Integer storeId,
        @Parameter(description = "Status to filter on", example = "CREATED")
        @RequestParam(required = false) final ShipmentItemStatus status,
        @Parameter(description = "Full text search by order number or name", example = "John Doe")
        @RequestParam(required = false) final String searchInput,
        @Parameter(description = "Optional from date", example = "2021-04-01")
        @RequestParam(required = false) final LocalDate fromDate,
        @Parameter(description = "Optional from to", example = "2021-04-10")
        @RequestParam(required = false) final LocalDate toDate,
        @Parameter(description = "Page number", example = "0")
        @RequestParam @NotNull final Integer page,
        @Parameter(description = "Page size", example = "10")
        @RequestParam @Min(1) @Max(100) final Integer size,
        @Parameter(description = "Sort direction", example = "ASC")
        @RequestParam(required = false, defaultValue = "ASC") final Sort.Direction sortDirection) {

        log.info("listReservations called with storeId: {}, status: {}, searchInput: {}, page: {}, size: {}, sortDirection: {}",
            storeId, status, searchInput, page, size, sortDirection);

        final var storePickupOrders = storePickupService.listStorePickupOrders(storeId, status, searchInput, fromDate, toDate, page, size, sortDirection);

        return ResponseEntity.ok(storePickupOrders);
    }

    @GetMapping(path = "{orderId}", produces = "application/json")
    @Operation(summary = "Get a reservation from its orderId", operationId = "getReservation")
    public ResponseEntity<StorePickupOrder> getStorePickupOrder(@Parameter(description = "The pickup orders orderId", example = "4ef308e3-7d29-4323-a0ac-3982052b498a")
                                                                @PathVariable("orderId") final String orderId) {

        log.info(">>> getStorePickupOrder {}", orderId);

        final var response = storePickupService.getStorePickupOrder(orderId);

        log.info("<<< getStorePickupOrder");

        return response.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping(path = "{orderId}", produces = "application/json")
    @Operation(summary = "Move reserved items back to stock", operationId = "handleCancelReservation")
    @ApiResponse(responseCode = "400", description = "If reservation is not found", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = HandleCancelReservationResponse.class)))
    public ResponseEntity<HandleCancelReservationResponse> handleCancelReservation(@Parameter(description = "The store pickup order id", required = true)
                                                                                   @PathVariable(name = "orderId") @NotEmpty final String orderId,
                                                                                   @Parameter(description = "Trigger notifications to the frontends after update")
                                                                                   @RequestParam(name = "triggerNotifications", required = false) final Boolean triggerNotifications) throws InputErrorException, InternalErrorException {

        final var handleCancelReservationResponse = storePickupService.handleCancelReservation(orderId, triggerNotifications == null || triggerNotifications);
        if (handleCancelReservationResponse == null) {
            return ResponseEntity.notFound().build();
        } else {
            return ResponseEntity.ok(handleCancelReservationResponse);
        }
    }

    @PutMapping(path = "{orderId}/{identifier}", produces = "application/json")
    @Operation(summary = "Move item to reservation drawer.", operationId = "prepareReservation")
    @ApiResponse(responseCode = "400", description = "If reservation is not found", content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "200", description = "Successful request", content = @Content(schema = @Schema(implementation = PrepareReservationResponse.class)))
    public ResponseEntity<PrepareReservationResponse> prepareReservation(@Parameter(description = "The store pickup order id", required = true)
                                                                         @PathVariable(name = "orderId") @NotEmpty final String orderId,
                                                                         @Parameter(description = "The identifier that was scanned, EAN or IMEI", required = true)
                                                                         @PathVariable(name = "identifier") @NotEmpty final String identifier,
                                                                         @Parameter(description = "Trigger notifications to the frontends after update")
                                                                         @RequestParam(name = "triggerNotifications", required = false) final Boolean triggerNotifications) throws InputErrorException, InternalErrorException {

        log.info(">>> prepareReservation orderId: {}, identifier: {}, triggerNotifications: {}", orderId, identifier, triggerNotifications);
        PrepareReservationResponse prepareReservationResponse = storePickupService.prepareReservation(orderId, identifier, triggerNotifications == null || triggerNotifications);
        if (prepareReservationResponse == null) {
            return ResponseEntity.notFound().build();
        } else {
            return ResponseEntity.ok(prepareReservationResponse);
        }
    }
}
