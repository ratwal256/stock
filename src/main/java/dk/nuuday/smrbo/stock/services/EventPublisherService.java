package dk.nuuday.smrbo.stock.services;


import dk.nuuday.smrbo.events.stock.AbstractStockEvent;
import dk.nuuday.smrbo.events.stock.ItemMoveEvent;
import dk.nuuday.smrbo.events.stock.ItemRemoveEvent;
import dk.nuuday.smrbo.events.stock.ItemReturnEvent;
import dk.nuuday.smrbo.stock.mappers.ItemEventMapper;
import dk.nuuday.smrbo.stock.model.item.RemoveItemsRequest;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.returns.Item;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsRequest;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class EventPublisherService {
    private final KafkaTemplate<String, AbstractStockEvent> kafkaTemplate;
    private final ItemEventMapper mapper;

    @Observed
    public void publishReturnItems(final ReturnItemsRequest request, final Item returnItem) {
        log.info(">>> publishReturnItems, items {} ", request);
        ItemReturnEvent itemReturnEvent = mapper.returnItemToEvent(request);
        kafkaTemplate.sendDefault(itemReturnEvent);
        log.info("<<< publishReturnItems, done ");
    }

    @Observed
    public void publishRemoveItems(final RemoveItemsRequest request) {
        log.info(">>> publishRemoveItems, items {} ", request);
        ItemRemoveEvent itemRemoveEvent = mapper.removeItemToEvent(request);
        kafkaTemplate.sendDefault(itemRemoveEvent);
        log.info("<<< publishRemoveItems, done ");
    }

    @Observed
    public void publishMoveItem(final String shipmentTrackingId,
                                final String rootReference,
                                final String reference,
                                final Integer storeId,
                                final SerialDetail serialDetail) {

        log.info(">>> publishMoveItem, shipmentTrackingId {}, rootReference {}, reference {}, storeId {}, serialDetail {}",
            shipmentTrackingId, rootReference, reference, storeId, serialDetail);

        var moveEvent = ItemMoveEvent.builder()
            .shipmentTrackingId(shipmentTrackingId)
            .rootReference(rootReference)
            .storeId(storeId)
            .reference(reference)
            .build();

        if (serialDetail == null) {
            kafkaTemplate.sendDefault(moveEvent);
        } else {
            log.info("serialDetail {}", serialDetail);
            moveEvent.setSerialDetails(List.of(dk.nuuday.smrbo.events.stock.SerialDetail.builder()
                .type(serialDetail.getType().name())
                .value(serialDetail.getValue())
                .build()));
            kafkaTemplate.sendDefault(moveEvent);
        }
        log.info("<<< publishMoveItem, done");
    }
}
