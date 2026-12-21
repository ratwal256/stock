package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.events.AbstractShipmentEvent;
import dk.nuuday.smrbo.events.OrderCancelledEvent;
import dk.nuuday.smrbo.model.iris.CreateOrderRequest;
import dk.nuuday.smrbo.model.shipping.StorePickupItem;
import dk.nuuday.smrbo.model.shipping.StorePickupShipment;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.frontend.FrontendNotification;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ScanItemResponse;
import dk.nuuday.smrbo.stock.model.item.ScanItemResult;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.item.ShipmentItemStatus;
import dk.nuuday.smrbo.stock.model.reservations.Destination;
import dk.nuuday.smrbo.stock.model.reservations.HandleCancelReservationResponse;
import dk.nuuday.smrbo.stock.model.reservations.ListReservationsResponse;
import dk.nuuday.smrbo.stock.model.reservations.PrepareReservationResponse;
import dk.nuuday.smrbo.stock.model.reservations.PrepareReservationResult;
import dk.nuuday.smrbo.stock.model.reservations.StorePickupOrder;
import dk.nuuday.smrbo.stock.model.reservations.StorePickupOrderItem;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.model.stock.StoreItemSupply;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemEventRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.facade.ShippingFacadeService;
import dk.nuuday.smrbo.stock.services.facade.StoreFacadeService;
import dk.nuuday.smrbo.stock.utils.SerialDetailUtils;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.data.domain.Sort;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class StorePickupService {

    private final StockMoveService stockMoveService;
    private final ReservationService reservationService;
    private final EventPublisherService eventPublisherService;
    private final KafkaTemplate<String, AbstractShipmentEvent> kafkaTemplate;
    private final StockItemEventRepository stockItemEventRepository;
    private final FrontendNotifierService frontendNotifierService;
    private final ShippingFacadeService shippingFacadeService;
    private final StockItemRepository stockItemRepository;
    private final ItemDetailsRepository itemDetailsRepository;
    private final ItemScannerService itemScannerService;
    private final Tracer tracer;
    private final WorkTasksService workTasksService;
    private final StoreFacadeService storeFacadeService;
    private final StoreItemService storeItemService;

    public Optional<StorePickupOrder> getStorePickupOrder(final String orderId) {
        final var pickupShipment = shippingFacadeService.getStorePickupShipment(orderId);
        return pickupShipment.map(this::getStorePickupOrder);
    }

    public ListReservationsResponse listStorePickupOrders(final Integer storeId,
                                                          final ShipmentItemStatus status,
                                                          final String searchInput,
                                                          final LocalDate fromDate,
                                                          final LocalDate toDate,
                                                          final Integer page,
                                                          final Integer size,
                                                          final Sort.Direction sortDirection) {

        final var storePickupShipments = shippingFacadeService.getStorePickupShipments(storeId, status, searchInput, fromDate, toDate, page, size, sortDirection);
        final var storePickupOrders = new ArrayList<StorePickupOrder>();

        for (StorePickupShipment shipment : storePickupShipments.getStorePickupShipments()) {
            if (!shipment.getItems().isEmpty()) {
                storePickupOrders.add(getStorePickupOrder(shipment));
            }
        }

        return ListReservationsResponse
            .builder()
            .message("Listing store pickup orders")
            .result(Result.SUCCESS)
            .storePickupOrders(storePickupOrders)
            .pageNumber(storePickupShipments.getPageNumber())
            .pageSize(storePickupShipments.getPageSize())
            .totalNumberOfItems(storePickupShipments.getTotalNumberOfItems())
            .totalNumberOfPages(storePickupShipments.getTotalNumberOfPages())
            .trackingId(getTrackingId())
            .build();
    }

    @NotNull
    private StorePickupOrder getStorePickupOrder(final StorePickupShipment shipment) {
        final var itemNumbers = shipment.getItems().stream()
            .map(StorePickupItem::getItemNumber)
            .toList();

        final var stockStatus = stockItemRepository.countStoreSupply(shipment.getStoreId(), StatusType.SELLABLE, itemNumbers).stream()
            .collect(Collectors.toMap(StoreItemSupply::getItemNumber, StoreItemSupply::getSupplyCount));

        final var itemDetails = itemDetailsRepository.findAllById(itemNumbers);

        // Use the first items status unless it is cancel created or created since that is the status of the whole order
        ShipmentItemStatus status = ShipmentItemStatus.valueOf(shipment.getItems().get(0).getStatus().toString());
        if (shipment.getItems().stream().anyMatch(item -> item.getStatus() == StorePickupItem.StatusEnum.CANCEL_CREATED)) {
            status = ShipmentItemStatus.CANCEL_CREATED;
        } else if (shipment.getItems().stream().anyMatch(item -> item.getStatus() == StorePickupItem.StatusEnum.CREATED)) {
            status = ShipmentItemStatus.CREATED;
        }

        var storeName = storeFacadeService.getStore(shipment.getStoreId()).getName();

        final var order = StorePickupOrder.builder()
            .storeId(shipment.getStoreId())
            .storeName(storeName)
            .orderId(shipment.getShipmentReference())
            .orderDate(shipment.getCreatedAt())
            .updatedDate(shipment.getItems().getLast().getUpdatedAt())
            .cancelledDate(shipment.getCancelledAt())
            .customerName(shipment.getCustomerName())
            .customerEmail(shipment.getCustomerEmail())
            .customerMobileNumber(shipment.getCustomerMobileNumber())
            .status(status)
            .quoteNumber(shipment.getQuoteNumber())
            .build();

        for (final var shipmentItem : shipment.getItems()) {

            var itemDetail = itemDetails.stream()
                .filter(id -> id.getItemNumber().equals(shipmentItem.getItemNumber()))
                .findFirst()
                .orElse(null);

            final var serialType = itemDetail != null ? itemDetail.getItemSerialType() : ItemDetailType.NONE;
            final var inStock = stockStatus.getOrDefault(shipmentItem.getItemNumber(), 0);

            final var orderItem = StorePickupOrderItem.builder()
                .itemNumber(shipmentItem.getItemNumber())
                .ean(itemDetail != null ? itemDetail.getEan() : null)
                .description(itemDetail != null ? itemDetail.getDescription() : null)
                .quantity(shipmentItem.getQuantity())
                .inStock(inStock == 0 && serialType == ItemDetailType.ICCID ? 1 : inStock)
                .serialType(serialType)
                .serialDetail(shipmentItem.getSerialDetails() != null ? SerialDetail.builder()
                    .type(ItemDetailType.valueOf(shipmentItem.getSerialDetails().getType().toString()))
                    .value(shipmentItem.getSerialDetails().getValue())
                    .build() : null)
                .status(ShipmentItemStatus.valueOf(shipmentItem.getStatus().toString()))
                .reference(shipmentItem.getReference())
                .build();

            final var cancelStates = List.of(StorePickupItem.StatusEnum.CANCEL_CREATED, StorePickupItem.StatusEnum.CANCELLED);
            if (cancelStates.contains(shipmentItem.getStatus())) {
                orderItem.setDestination(shipmentItem.getSerialDetails() == null ? Destination.DISPLAY : Destination.STOCK);
            }

            order.getItems().add(orderItem);
        }

        order.setTotalItemCount(shipment.getItems().stream().mapToInt(StorePickupItem::getQuantity).sum());

        final long numberOfItemsInStock = order.getItems().stream().filter(item -> item.getInStock() >= item.getQuantity()).count();
        order.setTotalInStockCount((int) numberOfItemsInStock);

        final long numberOfItemsScanned = order.getItems().stream().filter(item -> item.getStatus() == ShipmentItemStatus.RESERVED).count();
        order.setTotalScannedCount((int) numberOfItemsScanned);
        return order;
    }

    public PrepareReservationResponse prepareReservation(final String orderId, final String identifier, final boolean triggerNotifications) throws InputErrorException, InternalErrorException {
        log.info(">>> prepareReservation: Preparing reservation for order {} and identifier {}", orderId, identifier);
        final var pickupShipment = shippingFacadeService.getStorePickupShipment(orderId);

        if (pickupShipment.isEmpty()) {

            return null;
        }

        final var storePickupOrder = getStorePickupOrder(pickupShipment.get());

        ScanItemResponse scannedItem = null;
        Optional<StorePickupOrderItem> pickupOrderItemOptional;
        SerialDetail serialDetail;

        if (SerialDetailUtils.isValidIcc(identifier)) {
            log.info(">>> prepareReservation: Identifier {} is an ICCID", identifier);

            pickupOrderItemOptional = storePickupOrder.getItems().stream()
                .filter(item -> item.getSerialType() == ItemDetailType.ICCID
                    && item.getStatus() == ShipmentItemStatus.CREATED).findFirst();

            if (pickupOrderItemOptional.isEmpty()) {
                return PrepareReservationResponse.builder()
                    .result(PrepareReservationResult.ITEM_NOT_IN_RESERVATION)
                    .message("Found no pending simcard in reservation")
                    .storePickupOrder(storePickupOrder)
                    .trackingId(getTrackingId())
                    .build();
            }

            serialDetail = SerialDetail.builder()
                .type(ItemDetailType.ICCID)
                .value(identifier)
                .build();

        } else {

            final var scanResult = itemScannerService.scanItem(identifier, null);
            scannedItem = scanResult;
            final var errorsToPassOn = List.of(ScanItemResult.SCAN_IMEI_NO, ScanItemResult.SCAN_SERIAL_NO, ScanItemResult.UNKNOWN_ITEM, ScanItemResult.UNKNOWN_EAN);
            if (errorsToPassOn.contains(scannedItem.getScanResult())) {
                return PrepareReservationResponse.builder()
                    .result(PrepareReservationResult.valueOf(scannedItem.getScanResult().toString()))
                    .message(scannedItem.getMessage())
                    .storePickupOrder(storePickupOrder)
                    .trackingId(getTrackingId())
                    .build();
            }

            pickupOrderItemOptional = storePickupOrder.getItems().stream()
                .filter(item -> item.getItemNumber().equals(scanResult.getItemDetails().getItemNumber())
                    && item.getStatus() == ShipmentItemStatus.CREATED).findFirst();

            if (pickupOrderItemOptional.isEmpty()) {
                return PrepareReservationResponse.builder()
                    .result(PrepareReservationResult.ITEM_NOT_IN_RESERVATION)
                    .message("Pending item " + scannedItem.getItemDetails().getItemNumber() + " not found in reservation")
                    .storePickupOrder(storePickupOrder)
                    .trackingId(getTrackingId())
                    .build();
            }

            serialDetail = scannedItem.getUnitDetails() != null ? scannedItem.getUnitDetails().getSerialDetail() : null;
        }

        final var pickupOrderItem = pickupOrderItemOptional.get();
        log.info("Preparing reservation for order {} and identifier {} - found item {}", orderId, identifier, pickupOrderItem.getItemNumber());

        final var shipmentTrackingId = pickupShipment.get().getShipmentReference();
        final var rootReference = pickupShipment.get().getRootReference();
        final var reservation = reservationService.getReservation(rootReference);
        final var reservationItem = reservation.getReservationItems().stream()
            .filter(item -> item.getItemNumber().equals(pickupOrderItem.getItemNumber())
                && item.getReference().equals(pickupOrderItem.getReference()))
            .findFirst().orElse(null);

        if (reservationItem == null) {
            throw new InternalErrorException("Reservation item not found for rootReference " + rootReference + " and itemNumber " + pickupOrderItem.getItemNumber());
        }

        final var storeId = reservationItem.getStoreId();
        if (scannedItem != null) {
            final var reservationItemNumber = reservationItem.getItemNumber();

            final var stockItem = scannedItem.getItemDetails().getItemSerialType() != ItemDetailType.NONE
                ? stockMoveService.getStockItemBySerialDetail(scannedItem.getUnitDetails().getSerialDetail())
                : stockMoveService.getStockItemByItemNumber(reservationItemNumber, storeId);

            if (stockItem.isEmpty()) {
                throw new InternalErrorException("Stock item not found for rootReference " + rootReference + " and itemNumber " + pickupOrderItem.getItemNumber());
            }

            if (!stockItem.get().getStoreId().equals(storeId)) {
                return PrepareReservationResponse.builder()
                    .result(PrepareReservationResult.ITEM_IN_OTHER_STORE)
                    .message("Identifier " + identifier + " is in a different store")
                    .storePickupOrder(storePickupOrder)
                    .trackingId(getTrackingId())
                    .build();
            }

            if (!stockItem.get().getStatus().equals(StatusType.SELLABLE)) {
                return PrepareReservationResponse.builder()
                    .result(PrepareReservationResult.ITEM_NOT_SELLABLE)
                    .message("Identifier " + identifier + " is not sellable")
                    .storePickupOrder(storePickupOrder)
                    .trackingId(getTrackingId())
                    .build();
            }

            final var updatedStockItem = stockMoveService.moveToReservationDrawer(orderId, stockItem.get());
            if (updatedStockItem.getLocation() != LocationType.RESERVATION_DRAWER) {
                throw new InternalErrorException("Failed to move item to reservation drawer for rootReference " + orderId + " and itemNumber " + pickupOrderItem.getItemNumber());
            }
        }

        eventPublisherService.publishMoveItem(shipmentTrackingId, rootReference, reservationItem.getReference(), storeId, serialDetail);

        reservationService.cancelReservation(null, reservationItem.getReference(), null);

        pickupOrderItem.setStatus(ShipmentItemStatus.RESERVED);
        pickupOrderItem.setSerialDetail(serialDetail);

        final long numberOfItemsScanned = storePickupOrder.getItems().stream().filter(item -> item.getStatus() == ShipmentItemStatus.RESERVED).count();
        storePickupOrder.setTotalScannedCount((int) numberOfItemsScanned);

        if (storePickupOrder.getTotalScannedCount().equals(storePickupOrder.getTotalItemCount())) {
            storePickupOrder.setStatus(ShipmentItemStatus.RESERVED);
            storePickupOrder.setTotalInStockCount(storePickupOrder.getTotalItemCount());
            workTasksService.sendNotification(storeId);
        }

        if (triggerNotifications) {
            frontendNotifierService.sendNotificationToFrontend(FrontendNotification.builder()
                .type("storePickup")
                .storeId(storeId)
                .payload("update")
                .build());
        }

        log.info("<<< prepareReservation");
        return PrepareReservationResponse.builder()
            .trackingId(getTrackingId())
            .result(PrepareReservationResult.SUCCESS)
            .storePickupOrder(storePickupOrder)
            .message("Item moved to reservation shelf.")
            .build();
    }

    public HandleCancelReservationResponse handleCancelReservation(final String orderId, final boolean triggerNotifications) throws InputErrorException, InternalErrorException {
        log.info(">>> handleCancelReservation: Confirm cancel reservation for order {}", orderId);
        final var pickupShipment = shippingFacadeService.getStorePickupShipment(orderId);

        if (pickupShipment.isEmpty()) {
            return null;
        }

        final var storePickupOrder = getStorePickupOrder(pickupShipment.get());

        if (storePickupOrder.getItems().stream().noneMatch(item -> item.getStatus() == ShipmentItemStatus.CANCEL_CREATED)) {
            throw new InputErrorException("No items to cancel.");
        }

        // Make sure we move the correct items back to stock
        final var itemEventKey = new ArrayList<ItemEventKeyType>();
        final var itemEventValue = new ArrayList<String>();
        itemEventKey.add(ItemEventKeyType.ORDER_ID);
        itemEventValue.add(orderId);

        final var stockItemEvents = stockItemEventRepository.getStockItemEventsByKeyInAndValueIn(itemEventKey, itemEventValue);

        if (stockItemEvents == null || stockItemEvents.isEmpty()) {
            var items = storePickupOrder.getItems();
            if (items == null || items.isEmpty()) {
                throw new InternalErrorException("No items found in the store pickup order");
            }

            for (StorePickupOrderItem currentItem : items) {

                var itemNumber = currentItem.getItemNumber();
                var itemDetails = storeItemService.itemDetailsBuilder(itemNumber);
                if (itemDetails.getItemSerialType() == ItemDetailType.ICCID) {
                    break;
                } else {
                    throw new InternalErrorException("Unable to find the reserved items for order " + orderId);
                }
            }
        }
        if (stockItemEvents != null) {
            final var stockItems = stockItemEvents.stream()
                .map(StockItemEvent::getStockItem)
                .filter(item -> item.getStatus() == StatusType.RESERVED)
                .toList();

            for (var stockItem : stockItems) {
                final var updatedStockItem = stockMoveService.moveFromReservationDrawer(orderId, stockItem);
                if (updatedStockItem.getLocation() != LocationType.IN_STORE) {
                    throw new InternalErrorException("Something went wrong while moving to stock.");
                }
            }
        }


        storePickupOrder.setStatus(ShipmentItemStatus.CANCELLED);
        storePickupOrder.getItems().forEach(item -> item.setStatus(ShipmentItemStatus.CANCELLED));

        final var orderCancelledEvent = new OrderCancelledEvent();
        orderCancelledEvent.setShipmentTrackingId(orderId);
        orderCancelledEvent.setOrderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name());
        kafkaTemplate.send("shipment", orderCancelledEvent);

        if (triggerNotifications) {
            frontendNotifierService.sendNotificationToFrontend(FrontendNotification.builder()
                .type("storePickup")
                .storeId(storePickupOrder.getStoreId())
                .payload("update")
                .build());
        }

        workTasksService.sendNotification(storePickupOrder.getStoreId());

        log.info("<<< handleCancelReservation");
        return HandleCancelReservationResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .storePickupOrder(storePickupOrder)
            .message("Items moved back to stock")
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
