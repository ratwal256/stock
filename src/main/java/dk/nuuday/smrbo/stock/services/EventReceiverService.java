package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.events.AbstractShipmentEvent;
import dk.nuuday.smrbo.events.OrderAcceptedEvent;
import dk.nuuday.smrbo.events.OrderCancelledEvent;
import dk.nuuday.smrbo.events.stock.DeviceReturnStatusNotification;
import dk.nuuday.smrbo.events.stock.ReturnItemsEvent;
import dk.nuuday.smrbo.model.iris.CreateOrderRequest;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class EventReceiverService {

    private final ReservationService reservationService;

    private final ReturnItemService returnItemService;
    private final ItemDetailsRepository itemDetailsRepository;

    @KafkaListener(topics = "shipment", groupId = "reservations")
    @Transactional
    public void receiveEvents(AbstractShipmentEvent event) {
        log.info("Received event {}", event);

        if (event instanceof OrderAcceptedEvent orderAcceptedEvent) {
            handleOrderAcceptedEvent(orderAcceptedEvent);
        } else if (event instanceof OrderCancelledEvent orderCancelledEvent) {
            handleOrderCancelledEvent(orderCancelledEvent);
        }
    }

    @KafkaListener(topics = "return-items", groupId = "return-items-updates")
    public void receiveReturnItemEvents(ReturnItemsEvent event) {
        if (event instanceof DeviceReturnStatusNotification notification) {
            log.info("Received event {}", notification);
            handleReturnItemEvent(notification);
        }
    }

    private void handleReturnItemEvent(final DeviceReturnStatusNotification itemReturnEvent) {
        try {
            returnItemService.publishUpdatedReturnItems(itemReturnEvent);
        } catch (Exception e) {
            log.error("Unable to send device return notification status items", e);
            log.error("{}", itemReturnEvent);
        }
    }

    private void handleOrderAcceptedEvent(final OrderAcceptedEvent orderAcceptedEvent) {
        log.info("Received order accepted event {}", orderAcceptedEvent);
        if (orderAcceptedEvent.getShipmentTrackingId() != null
            && CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name().equals(orderAcceptedEvent.getOrderType())) {

            try {
                for (OrderAcceptedEvent.AcceptedOrderLine orderLine : orderAcceptedEvent.getOrderLines()) {

                    final var itemDetail = itemDetailsRepository.findFirstByItemNumber(orderLine.getItemNumber());
                    if (itemDetail.isPresent()) {
                        final var itemDetails = itemDetail.get();
                        if (itemDetails.isBackOrderActive()) {
                            itemDetailsRepository.increaseBackOrderCount(orderLine.getItemNumber(), 1);
                        }
                    }

                    reservationService.cancelReservation(null, orderLine.getReference(), null);
                }
            } catch (InputErrorException e) {
                log.error("Unable to cancel reservation", e);
            }
        }
    }

    private void handleOrderCancelledEvent(final OrderCancelledEvent orderCancelledEvent) {
        log.info("Received order cancelled event {}", orderCancelledEvent);
        if (orderCancelledEvent.getShipmentTrackingId() != null
            && CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name().equals(orderCancelledEvent.getOrderType())
            && (orderCancelledEvent.getOrderLines() != null)) {

                for (OrderCancelledEvent.CancelledOrderLine orderLine : orderCancelledEvent.getOrderLines()) {

                    final var itemDetail = itemDetailsRepository.findFirstByItemNumber(orderLine.getItemNumber());
                    if (itemDetail.isPresent()) {
                        final var itemDetails = itemDetail.get();
                        if (itemDetails.isBackOrderActive()) {
                            itemDetailsRepository.increaseBackOrderCount(orderLine.getItemNumber(), -1);
                        }
                    }
                }

        }
    }
}
