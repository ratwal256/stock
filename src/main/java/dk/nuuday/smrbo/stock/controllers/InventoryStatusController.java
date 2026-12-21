package dk.nuuday.smrbo.stock.controllers;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.inventory.CompleteInventoryStatusRequest;
import dk.nuuday.smrbo.stock.model.inventory.ConfigureInventoryStatusResponse;
import dk.nuuday.smrbo.stock.model.inventory.CountedBy;
import dk.nuuday.smrbo.stock.model.inventory.GetInventoryStatusItemsResponse;
import dk.nuuday.smrbo.stock.model.inventory.InventoryItemStatus;
import dk.nuuday.smrbo.stock.model.inventory.InventoryScanResponse;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusItemCountChangeResponse;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusResponse;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusSummary;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusType;
import dk.nuuday.smrbo.stock.model.inventory.ListInventoryStatusResponse;
import dk.nuuday.smrbo.stock.model.inventory.Status;
import dk.nuuday.smrbo.stock.services.InventoryStatusService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@Slf4j
@Tag(name = "InventoryStatus", description = "Operations for doing inventory status")
@RequestMapping(path = {"/v1/inventory-status"})
@RequiredArgsConstructor
@Validated
public class InventoryStatusController {
    private final InventoryStatusService inventoryStatusService;

    @GetMapping(produces = "application/json")
    @Operation(summary = "Search inventory status history", operationId = "listInventoryStatus")
    public ResponseEntity<ListInventoryStatusResponse> listInventoryStatus(
        @Parameter(description = "Store id to filter on", example = "7859")
        @RequestParam(required = false) final Integer storeId,
        @Parameter(description = "Status type to filter on", example = "FULL")
        @RequestParam(required = false) final InventoryStatusType statusType,
        @Parameter(description = "Status of the inventory status to filter on", example = "CREATED")
        @RequestParam(required = false) final Status status,
        @Parameter(description = "Optional from date", example = "2021-04-01")
        @RequestParam(required = false) final LocalDate fromDate,
        @Parameter(description = "Optional from to", example = "2021-04-10")
        @RequestParam(required = false) final LocalDate toDate,
        @Parameter(description = "Page number", example = "0")
        @RequestParam @NotNull final Integer page,
        @Parameter(description = "Page size", example = "10")
        @RequestParam @Min(1) @Max(100) final Integer size,
        @Parameter(description = "Sort direction", example = "ASC")
        @RequestParam(defaultValue = "ASC") final Sort.Direction sortDirection) {

        log.info(">>> listInventoryStatus storeId {} statusType {} status {} fromDate {} toDate {} page {} size {} sortDirection {}",
            storeId, statusType, status, fromDate, toDate, page, size, sortDirection);

        final var pageRequest = PageRequest.of(page, size, sortDirection, "createdAt");
        final var response = inventoryStatusService.listInventoryStatus(storeId, statusType, status, fromDate, toDate, pageRequest);

        return ResponseEntity.ok(response);
    }

    @GetMapping(path = "/{storeId}/{id}", produces = "application/json")
    @Operation(summary = "Add an item group to a partial inventory status", operationId = "getInventoryStatusSummary")
    public InventoryStatusSummary getInventoryStatusSummary(@Parameter(description = "Id of a specific store", example = "7858")
                                                            @PathVariable @NotNull final Integer storeId,
                                                            @Parameter(description = "Id of the inventory status", example = "123141")
                                                            @PathVariable @NotNull final Long id) throws InputErrorException {

        log.info(">>> getInventoryStatusDetails storeId {}, id {}", storeId, id);

        final var inventoryStatus = inventoryStatusService.getInventoryStatusSummary(storeId, id);

        log.info("<<< getInventoryStatusDetails");
        return inventoryStatus;
    }

    @DeleteMapping(path = "/{storeId}/{id}", produces = "application/json")
    @Operation(summary = "Delete an inventory status", operationId = "deleteInventoryStatus")
    public InventoryStatusResponse deleteInventoryStatus(@Parameter(description = "Id of a specific store", example = "7858")
                                                         @PathVariable @NotNull final Integer storeId,
                                                         @Parameter(description = "Id of the inventory status", example = "123141")
                                                         @PathVariable @NotNull final Long id) throws InputErrorException {

        log.info(">>> deleteInventoryStatus storeId {}, id {}", storeId, id);

        final var inventoryStatus = inventoryStatusService.deleteInventoryStatus(storeId, id);

        log.info("<<< deleteInventoryStatus");
        return inventoryStatus;
    }

    @GetMapping(path = "/{storeId}/{id}/items", produces = "application/json")
    @Operation(summary = "Get details about items in inventory status", operationId = "getInventoryStatusItems")
    public ResponseEntity<GetInventoryStatusItemsResponse> getInventoryStatusItems(
        @Parameter(description = "Id of a specific store", example = "7858")
        @PathVariable @NotNull final Integer storeId,
        @Parameter(description = "Id of the inventory status", example = "123141")
        @PathVariable @NotNull final Long id,
        @Parameter(description = "The items status in the inventory count", example = "EXPECTED")
        @RequestParam @NotNull final InventoryItemStatus itemStatus,
        @Parameter(description = "Items counted by", example = "USER")
        @RequestParam(required = false) final CountedBy countedBy,
        @Parameter(description = "IRIS item group to filter on", example = "AJ22")
        @RequestParam(required = false) final String itemGroup,
        @Parameter(description = "Search for itemNumber or description", example = "602152")
        @RequestParam(required = false) final String searchInput,
        @Parameter(description = "Page number", example = "0")
        @RequestParam @NotNull final Integer page,
        @Parameter(description = "Page size", example = "10")
        @RequestParam @Min(1) @Max(10000) final Integer size) throws InputErrorException {

        log.info(">>> getInventoryStatusItems storeId {} id {} itemStatus {} countedBy {} itemGroup {} searchInput {} page {} size {}",
            storeId, id, itemStatus, countedBy, itemGroup, searchInput, page, size);

        final var pageRequest = PageRequest.of(page, size, Sort.Direction.DESC, "updatedAt");
        final var response = inventoryStatusService.getInventoryStatusItems(storeId, id, itemStatus, countedBy, itemGroup, searchInput, pageRequest);

        return ResponseEntity.ok(response);
    }

    @PostMapping(path = "/{storeId}", produces = "application/json")
    @Operation(summary = "Create a new inventory status for a storeId", operationId = "createInventoryStatus")
    public ConfigureInventoryStatusResponse createInventoryStatus(@Parameter(description = "Id of a specific store", example = "7858")
                                                                  @PathVariable final Integer storeId,
                                                                  @Parameter(description = "The type of status", example = "FULL")
                                                                  @RequestParam final InventoryStatusType statusType) {

        log.info(">>> createInventoryStatus storeId {} with type {}", storeId, statusType);

        final var inventoryStatus = inventoryStatusService.createInventoryStatus(storeId, statusType);

        log.info("<<< createInventoryStatus");
        return inventoryStatus;
    }

    @PutMapping(path = "/{storeId}/{id}/item-group", produces = "application/json")
    @Operation(summary = "Add an item group to a partial inventory status", operationId = "addItemGroupToPartialStatus")
    public ConfigureInventoryStatusResponse addItemGroupToPartialStatus(@Parameter(description = "Id of a specific store", example = "7858")
                                                                        @PathVariable @NotNull final Integer storeId,
                                                                        @Parameter(description = "Id of the inventory status", example = "123141")
                                                                        @PathVariable @NotNull final Long id,
                                                                        @Parameter(description = "The IRIS item group to add", example = "RA09")
                                                                        @RequestParam @NotEmpty final String itemGroup) throws InputErrorException {

        log.info(">>> addItemGroupToPartialStatus storeId {}, id {}, itemGroup {}", storeId, id, itemGroup);

        final var inventoryStatus = inventoryStatusService.addItemGroupToPartialStatus(storeId, id, itemGroup);

        log.info("<<< addItemGroupToPartialStatus");
        return inventoryStatus;
    }

    @DeleteMapping(path = "/{storeId}/{id}/item-group", produces = "application/json")
    @Operation(summary = "Remove an item group from a partial inventory status", operationId = "deleteItemGroupFromPartialStatus")
    public ConfigureInventoryStatusResponse deleteItemGroupFromPartialStatus(@Parameter(description = "Id of a specific store", example = "7858")
                                                                             @PathVariable @NotNull final Integer storeId,
                                                                             @Parameter(description = "Id of the inventory status", example = "123141")
                                                                             @PathVariable @NotNull final Long id,
                                                                             @Parameter(description = "The IRIS item group to remove", example = "RA09")
                                                                             @RequestParam @NotEmpty final String itemGroup) throws InputErrorException {

        log.info(">>> deleteItemGroupFromPartialStatus storeId {}, id {}, itemGroup {}", storeId, id, itemGroup);

        final var inventoryStatus = inventoryStatusService.deleteItemGroupFromPartialStatus(storeId, id, itemGroup);

        log.info("<<< deleteItemGroupFromPartialStatus");
        return inventoryStatus;
    }

    @PutMapping(path = "/{storeId}/{id}/item-number", produces = "application/json")
    @Operation(summary = "Add an item group to a partial inventory status", operationId = "addItemNumberToPartialStatus")
    public ConfigureInventoryStatusResponse addItemNumberToPartialStatus(@Parameter(description = "Id of a specific store", example = "7858")
                                                                         @PathVariable @NotNull final Integer storeId,
                                                                         @Parameter(description = "Id of the inventory status", example = "123141")
                                                                         @PathVariable @NotNull final Long id,
                                                                         @Parameter(description = "The IRIS item number to add", example = "601575")
                                                                         @RequestParam @NotEmpty final String itemNumber) throws InputErrorException {

        log.info(">>> addItemNumberToPartialStatus storeId {}, id {}, itemNumber {}", storeId, id, itemNumber);

        final var inventoryStatus = inventoryStatusService.addItemNumberToPartialStatus(storeId, id, itemNumber);

        log.info("<<< addItemNumberToPartialStatus");
        return inventoryStatus;
    }

    @DeleteMapping(path = "/{storeId}/{id}/item-number", produces = "application/json")
    @Operation(summary = "Remove an item group from a partial inventory status", operationId = "deleteItemNumberFromPartialStatus")
    public ConfigureInventoryStatusResponse deleteItemNumberFromPartialStatus(@Parameter(description = "Id of a specific store", example = "7858")
                                                                              @PathVariable @NotNull final Integer storeId,
                                                                              @Parameter(description = "Id of the inventory status", example = "123141")
                                                                              @PathVariable @NotNull final Long id,
                                                                              @Parameter(description = "The IRIS item number to remove", example = "601575")
                                                                              @RequestParam @NotEmpty final String itemNumber) throws InputErrorException {

        log.info(">>> deleteItemNumberFromPartialStatus storeId {}, id {}, itemNumber {}", storeId, id, itemNumber);

        final var inventoryStatus = inventoryStatusService.deleteItemNumberFromPartialStatus(storeId, id, itemNumber);

        log.info("<<< deleteItemNumberFromPartialStatus");
        return inventoryStatus;
    }

    @PutMapping(path = "/{storeId}/{id}/join", produces = "application/json")
    @Operation(summary = "Join the authenticated user to the inventory status", operationId = "joinInventoryStatus")
    public ConfigureInventoryStatusResponse joinInventoryStatus(@Parameter(description = "Id of a specific store", example = "7858")
                                                                @PathVariable @NotNull final Integer storeId,
                                                                @Parameter(description = "Id of the inventory status", example = "123141")
                                                                @PathVariable @NotNull final Long id) throws InputErrorException {

        log.info(">>> joinInventoryStatus storeId {}, id {}", storeId, id);

        final var inventoryStatus = inventoryStatusService.joinInventoryStatus(storeId, id);

        log.info("<<< joinInventoryStatus");
        return inventoryStatus;
    }

    @PutMapping(path = "/{storeId}/{id}/begin", produces = "application/json")
    @Operation(summary = "Begin the inventory status, changing status to IN_PROGRESS", operationId = "beginInventoryStatus")
    public ConfigureInventoryStatusResponse beginInventoryStatus(@Parameter(description = "Id of a specific store", example = "7858")
                                                                 @PathVariable @NotNull final Integer storeId,
                                                                 @Parameter(description = "Id of the inventory status", example = "123141")
                                                                 @PathVariable @NotNull final Long id) throws InputErrorException {

        log.info(">>> beginInventoryStatus storeId {}, id {}", storeId, id);

        final var inventoryStatus = inventoryStatusService.beginInventoryStatus(storeId, id);

        log.info("<<< beginInventoryStatus");
        return inventoryStatus;
    }

    @PutMapping(path = "/{storeId}/{id}/create-partial", produces = "application/json")
    @Operation(summary = "Confirm that groups and items for partial has been configured", operationId = "savePartialInventoryStatus")
    public ConfigureInventoryStatusResponse savePartialInventoryStatus(@Parameter(description = "Id of a specific store", example = "7858")
                                                                       @PathVariable @NotNull final Integer storeId,
                                                                       @Parameter(description = "Id of the inventory status", example = "123141")
                                                                       @PathVariable @NotNull final Long id) throws InputErrorException {

        log.info(">>> savePartialInventoryStatus storeId {}, id {}", storeId, id);

        final var inventoryStatus = inventoryStatusService.savePartialInventoryStatus(storeId, id);

        log.info("<<< savePartialInventoryStatus");
        return inventoryStatus;
    }

    @PutMapping(path = "/{storeId}/{id}/complete", produces = "application/json")
    @Operation(summary = "Complete the inventory status", operationId = "completeInventoryStatus")
    public InventoryStatusResponse completeInventoryStatus(@Parameter(description = "Id of a specific store", example = "7858")
                                                           @PathVariable @NotNull final Integer storeId,
                                                           @Parameter(description = "Id of the inventory status", example = "123141")
                                                           @PathVariable @NotNull final Long id,
                                                           @Parameter(description = "Notes about the status, explaining changes etc", example = "Changed this and that")
                                                           @RequestBody final CompleteInventoryStatusRequest request) throws InputErrorException, InternalErrorException {

        log.info(">>> completeInventoryStatus storeId {}, id {}", storeId, id);

        final var inventoryStatus = inventoryStatusService.completeInventoryStatus(storeId, id, request);

        log.info("<<< completeInventoryStatus");
        return inventoryStatus;
    }

    @PutMapping(path = "/{storeId}/{id}/scan/{identifier}", produces = "application/json")
    @Operation(summary = "Scan an item for the inventory status", operationId = "scanItemForStatusInventory")
    public InventoryScanResponse scanItemForStatusInventory(@Parameter(description = "Id of a specific store", example = "7858")
                                                            @PathVariable @NotNull final Integer storeId,
                                                            @Parameter(description = "Id of the inventory status", example = "123141")
                                                            @PathVariable @NotNull final Long id,
                                                            @Parameter(description = "The item identifier, EAN or IMEI/serial", example = "123141")
                                                            @PathVariable @NotNull final String identifier,
                                                            @Parameter(description = "Trigger notifications to the frontends after update")
                                                            @RequestParam(name = "triggerNotifications", required = false) final Boolean triggerNotifications,
                                                            @Parameter(description = "Optional serial number to add to items missing one for migration")
                                                            @RequestParam(name = "serialNumber", required = false) final String serialNumber) throws InputErrorException, InternalErrorException {

        log.info(">>> scanItem storeId: {}, id: {}, identifier: {}, serialNumber: {}", storeId, id, identifier, serialNumber);

        final var inventoryStatus = inventoryStatusService.scanItem(storeId, id, identifier, serialNumber, triggerNotifications == null || triggerNotifications);

        log.info("<<< scanItem {} - {} - {}", inventoryStatus.getResult(), inventoryStatus.getScanResult(), inventoryStatus.getItemDetails());
        return inventoryStatus;
    }

    @DeleteMapping(path = "/{storeId}/{id}/{itemNumber}", produces = "application/json")
    @Operation(summary = "Reset counted quantity for itemNumber", operationId = "resetCountedQuantity")
    public InventoryStatusItemCountChangeResponse resetCountedQuantity(@Parameter(description = "Id of a specific store", example = "7858")
                                                                       @PathVariable @NotNull final Integer storeId,
                                                                       @Parameter(description = "Id of the inventory status", example = "123141")
                                                                       @PathVariable @NotNull final Long id,
                                                                       @Parameter(description = "The items itemNumber", example = "601575")
                                                                       @PathVariable @NotNull final String itemNumber,
                                                                       @Parameter(description = "Optional serial value for serialized items", example = "3534243242")
                                                                       @RequestParam(name = "serialValue", required = false) final String serialValue) throws InputErrorException {

        log.info(">>> resetCountedQuantity storeId {}, id {}, itemNumber {}, serialValue {}", storeId, id, itemNumber, serialValue);

        final InventoryStatusItemCountChangeResponse inventoryStatus = inventoryStatusService.resetCountedQuantity(storeId, id, itemNumber, serialValue);

        log.info("<<< resetCountedQuantity");
        return inventoryStatus;
    }

    @PatchMapping(path = "/{storeId}/{id}/{itemNumber}", produces = "application/json")
    @Operation(summary = "Undo last counter increase", operationId = "undoLastCounterIncrease")
    public InventoryStatusItemCountChangeResponse undoLastCounterIncrease(@Parameter(description = "Id of a specific store", example = "7858")
                                                                          @PathVariable @NotNull final Integer storeId,
                                                                          @Parameter(description = "Id of the inventory status", example = "123141")
                                                                          @PathVariable @NotNull final Long id,
                                                                          @Parameter(description = "The items itemNumber", example = "601575")
                                                                          @PathVariable @NotNull final String itemNumber) throws InputErrorException {

        log.info(">>> undoLastCounterIncrease storeId {}, id {}, itemNumber {}", storeId, id, itemNumber);

        final InventoryStatusItemCountChangeResponse inventoryStatus = inventoryStatusService.undoLastCounterIncrease(storeId, id, itemNumber);

        log.info("<<< undoLastCounterIncrease {}", inventoryStatus);
        return inventoryStatus;
    }

    @PutMapping(path = "/{storeId}/{id}/{itemNumber}", produces = "application/json")
    @Operation(summary = "Confirm the counted quantity for a non serialized item", operationId = "confirmCountedQuantity")
    public InventoryStatusItemCountChangeResponse confirmCountedQuantity(@Parameter(description = "Id of a specific store", example = "7858")
                                                                         @PathVariable @NotNull final Integer storeId,
                                                                         @Parameter(description = "Id of the inventory status", example = "123141")
                                                                         @PathVariable @NotNull final Long id,
                                                                         @Parameter(description = "The items itemNumber", example = "601575")
                                                                         @PathVariable @NotEmpty final String itemNumber,
                                                                         @Parameter(description = "quantity", example = "10")
                                                                         @RequestParam @NotNull final Integer quantity,
                                                                         @Parameter(description = "The status the new items will get in the stock", example = "SELLABLE")
                                                                         @RequestParam @NotNull final StatusType status,
                                                                         @Parameter(description = "An optional comment on why the count was adjusted", example = "Found them behind a cupboard")
                                                                         @RequestParam(required = false) final String comment,
                                                                         @Parameter(description = "Trigger notifications to the frontends after update")
                                                                         @RequestParam(name = "triggerNotifications", required = false) final Boolean triggerNotifications) throws InputErrorException, InternalErrorException {

        log.info(">>> confirmCountedQuantity storeId {}, id {}, itemNumber {}, quantity {}, status {}, comment {}", storeId, id, itemNumber, quantity, status, comment);

        final InventoryStatusItemCountChangeResponse inventoryStatus = inventoryStatusService.confirmCountedQuantity(storeId, id, itemNumber, quantity, status, comment, triggerNotifications == null || triggerNotifications);

        log.info("<<< confirmCountedQuantity");
        return inventoryStatus;
    }

    @PostMapping(path = "/{storeId}/{id}/{itemNumber}", produces = "application/json")
    @Operation(summary = "Add an unexpected serial item to the inventory status", operationId = "addUnexpectedSerialItem")
    public InventoryStatusItemCountChangeResponse addUnexpectedSerialItem(@Parameter(description = "Id of a specific store", example = "7858")
                                                                          @PathVariable @NotNull final Integer storeId,
                                                                          @Parameter(description = "Id of the inventory status", example = "123141")
                                                                          @PathVariable @NotNull final Long id,
                                                                          @Parameter(description = "The items itemNumber", example = "601575")
                                                                          @PathVariable @NotEmpty final String itemNumber,
                                                                          @Parameter(description = "The serial value for the item")
                                                                          @RequestParam(name = "serialValue") @NotEmpty final String serialValue,
                                                                          @Parameter(description = "Status to give the item", example = "SELLABLE")
                                                                          @RequestParam(name = "status", required = false) final StatusType status,
                                                                          @Parameter(description = "A comment to save", example = "Found it behind a cupboard")
                                                                          @RequestParam(name = "comment", required = false) final String comment,
                                                                          @Parameter(description = "Trigger notifications to the frontends after update")
                                                                          @RequestParam(name = "triggerNotifications", required = false) final Boolean triggerNotifications) throws InputErrorException, InternalErrorException {

        log.info(">>> addUnexpectedSerialItem storeId {}, id {}, itemNumber {}, serialValue {}", storeId, id, itemNumber, serialValue);

        final InventoryStatusItemCountChangeResponse inventoryStatus = inventoryStatusService.addUnexpectedSerialItem(storeId, id, itemNumber, serialValue, status, comment, triggerNotifications == null || triggerNotifications);

        log.info("<<< addUnexpectedSerialItem");
        return inventoryStatus;
    }

    @DeleteMapping(path = "/{storeId}/{id}/{inventoryStatusItemId}/remove", produces = "application/json")
    @Operation(summary = "Remove an expected item from stock", operationId = "removeMissingItem")
    public InventoryStatusItemCountChangeResponse removeMissingItem(@Parameter(description = "Id of a specific store", example = "7858")
                                                                    @PathVariable @NotNull final Integer storeId,
                                                                    @Parameter(description = "Id of the inventory status", example = "123141")
                                                                    @PathVariable @NotNull final Long id,
                                                                    @Parameter(description = "Id of the inventory status item to remove", example = "12312341")
                                                                    @PathVariable @NotNull final Long inventoryStatusItemId,
                                                                    @Parameter(description = "Reason why item must be removed", example = "STOLEN")
                                                                    @RequestParam @NotNull final StatusType reason,
                                                                    @Parameter(description = "Current status for non serial items", example = "SELLABLE")
                                                                    @RequestParam(required = false) final StatusType fromStatus,
                                                                    @Parameter(description = "Number of items to remove if non serial item", example = "2")
                                                                    @RequestParam(required = false) final Integer quantity,
                                                                    @Parameter(description = "An optional comment", example = "Item is simply gone")
                                                                    @RequestParam(required = false) final String comment,
                                                                    @Parameter(description = "Trigger notifications to the frontends after update")
                                                                    @RequestParam(name = "triggerNotifications", required = false) final Boolean triggerNotifications) throws InputErrorException {

        log.info(">>> removeMissingItem storeId {}, id {}, inventoryStatusItemId {}, reason {}, comment {}, fromStatus {}", storeId, id, inventoryStatusItemId, reason, comment, fromStatus);

        final var inventoryStatus = inventoryStatusService.removeMissingItem(storeId, id, inventoryStatusItemId, reason, comment, fromStatus, quantity, triggerNotifications == null || triggerNotifications);

        log.info("<<< removeMissingItem");
        return inventoryStatus;
    }
}
