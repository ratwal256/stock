package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.RemoveItem;
import dk.nuuday.smrbo.stock.model.item.RemoveItemsRequest;
import dk.nuuday.smrbo.stock.model.item.RemoveItemsResponse;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class StockRemoveService {
    private final StockItemService stockItemService;
    private final EventPublisherService eventPublisherService;
    private final ReservationService reservationService;

    @Observed
    public RemoveItemsResponse removeStockItem(final RemoveItemsRequest request, final String tracingId) throws InputErrorException, InternalErrorException {
        log.info(">>> removeStockItem, request {} ", request);

        for (RemoveItem pickupItem : request.getItems()) {

            StockItem stockItem;

            if (pickupItem.getSerialDetail() != null) {

                var serialDetails = pickupItem.getSerialDetail();

                if (serialDetails.stream().anyMatch(detail -> detail.getType() == ItemDetailType.ICCID)) {
                    log.info("Ignore remove request with itemNumber {} since detail type was {}", pickupItem.getItemNumber(), ItemDetailType.ICCID);
                    eventPublisherService.publishRemoveItems(request);
                    //check and call cancelReservation
                    if(reservationService.checkReservationItemStatus(pickupItem.getReference())){
                        reservationService.cancelReservation(null, pickupItem.getReference(), null);
                    }
                    continue;
                }

                stockItem = stockItemService.findStockItemBySerialDetails(serialDetails);
                log.info("Package Collection request: request_storeId, pickup_itemNumber {} {}", request.getStoreId(), pickupItem.getItemNumber());

                validateRetrievedStockItem(request, serialDetails, stockItem);

            } else {

                final var stockItems = stockItemService.findStockItemByItemNumber(pickupItem.getItemNumber(), request.getStoreId()).stream()
                    .filter(it -> it.getStatus().equals(StatusType.SELLABLE) || it.getStatus().equals(StatusType.RESERVED))
                    .toList();

                if (stockItems.isEmpty()) {
                    log.info("Sellable stock item not found for itemNumber: {} storeId: {} and status SELLABLE", pickupItem.getItemNumber(), request.getStoreId());
                    throw new InputErrorException("Sellable stock item not found for itemNumber: " + pickupItem.getItemNumber());
                }

                if (request.getShipmentTrackingId() != null && !request.getShipmentTrackingId().isEmpty()) {
                    stockItem = stockItems.stream()
                        .filter(it -> request.getShipmentTrackingId().equals(it.getShipmentReference())
                            && it.getStatus().equals(StatusType.RESERVED))
                        .findFirst()
                        .or(() -> stockItems.stream().findFirst())
                        .orElseThrow(() -> new IllegalArgumentException(
                            "Stock item with RESERVED status not found for tracking ID: " + request.getShipmentTrackingId()));
                }

                else {
                    stockItem = stockItems.stream()
                        .filter(it -> it.getStatus().equals(StatusType.SELLABLE))
                        .findFirst()
                        .orElseThrow(() -> new InputErrorException("No SELLABLE stock item found for itemNumber: " + pickupItem.getItemNumber()));
                }

            }

            final var existingStatus = stockItem.getStatus();
            final var itemEventType = ItemEventType.getItemEventType(pickupItem.getShipmentStatus());

            if (!(stockItem.getItemNumber().equals(pickupItem.getItemNumber())
                  && stockItem.getStoreId().equals(request.getStoreId()))) {

                throw new InputErrorException("Invalid stock item details, storeId " + request.getStoreId() + " Item number " + pickupItem.getItemNumber());
            }

            stockItemService.createStockItemEvents(stockItem, request.getRootReference(),request.getQuoteNumber(), itemEventType,pickupItem.getReference());
            stockItem.setRemoved(LocalDateTime.now());
            stockItem.setLocation(LocationType.REMOVED_FROM_STOCK);
            stockItemService.updateStatus(stockItem, StatusType.HANDED_TO_CUSTOMER);

            if ( reservationService.checkReservationItemStatus(pickupItem.getReference())) {
                reservationService.cancelReservation(null, pickupItem.getReference(), null);
            }

            stockItemService.itemsChangedStatus(List.of(stockItem), existingStatus, stockItem.getStatus(), itemEventType);
            eventPublisherService.publishRemoveItems(request);
        }

        log.info("<<< removeStockItem");
        return RemoveItemsResponse.builder().trackingId(tracingId)
            .result(Result.SUCCESS)
            .message("Items removed successfully")
            .build();
    }

    private void validateRetrievedStockItem(RemoveItemsRequest request, List<SerialDetail> serialDetails, StockItem stockItem) throws InputErrorException {
        var itemLabel = serialDetails.getFirst().getType() + " value " + serialDetails.getFirst().getValue();

        if (stockItem == null) {
            log.info("Stock details not found for SerialDetail: {}", serialDetails);
            throw new InputErrorException("No Stock Item found, Invalid  Serial Details, " + serialDetails);
        } else if (!stockItemService.validateStockItem(stockItem, serialDetails)) {
            log.info("Invalid serial details corresponding to Stock Item: {} {}", serialDetails, stockItem);
            throw new InputErrorException("Invalid Serial Details, " + serialDetails);
        } else if (!stockItem.getStoreId().equals(request.getStoreId())) {
            throw new InputErrorException(itemLabel + " is not in the requested store");
        } else if (request.getItems() != null && request.getItems().get(0) != null &&  request.getItems().get(0).getOutletSale() != null && request.getItems().get(0).getOutletSale().equals("Y")) {
            if(!(stockItem.getRemoved() == null && stockItem.getStatus() == StatusType.IMPERFECT)) {
                throw new InputErrorException(itemLabel + " is not an outlet item");
            }
        } else if (!(stockItem.getRemoved() == null && (stockItem.getStatus() == StatusType.SELLABLE) || stockItem.getStatus() == StatusType.RESERVED)) {
            throw new InputErrorException(itemLabel + " is not sellable");
        }
    }

    public RemoveItemsResponse removeStockItemByItemNumber(final String itemNumber, final Integer storeId, final StatusType statusType, final String reason, final ItemEventType itemEventType) throws InputErrorException, InternalErrorException {
        log.info(">>> removeStockItemByItemNumber");
        final var stockItems = stockItemService.findStockItemByItemNumber(itemNumber, storeId).stream()
            .filter(stockItem -> stockItem.getStatus().equals(statusType))
            .toList();
        if (stockItems.isEmpty()) {
            log.info("Stock details not found for ean: {} storeId: {} and status {}", itemNumber, storeId, statusType);
            throw new InputErrorException("No Stock Item found, Invalid  ean, " + itemNumber);
        } else {
            //find the first item that is not removed
            final var stockItem = stockItems.stream().findFirst().orElse(null);

            stockItem.setRemoved(LocalDateTime.now());
            stockItemService.createStockItemEvents(stockItem, ItemEventKeyType.REASON, reason, itemEventType);
            stockItemService.itemRemovedFromSellableStock(stockItem, statusType, itemEventType);
        }
        log.info("<<< removeStockItemByItemNumber");
        return RemoveItemsResponse.builder()
            .result(Result.SUCCESS)
            .message("Item removed")
            .build();
    }
}
