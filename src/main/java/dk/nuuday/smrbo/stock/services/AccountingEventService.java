package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.events.accounting.AbstractAccountingEvent;
import dk.nuuday.smrbo.events.accounting.CostCenterType;
import dk.nuuday.smrbo.events.accounting.HandledFromVisitation;
import dk.nuuday.smrbo.events.accounting.ItemAdHocAddedToStock;
import dk.nuuday.smrbo.events.accounting.ItemDeterminedImperfect;
import dk.nuuday.smrbo.events.accounting.ItemDeterminedMissing;
import dk.nuuday.smrbo.events.accounting.ItemDiscarded;
import dk.nuuday.smrbo.events.accounting.ItemMovedFromDiscarded;
import dk.nuuday.smrbo.events.accounting.ItemMovedFromHandedToCustomer;
import dk.nuuday.smrbo.events.accounting.ItemMovedFromUsedInternally;
import dk.nuuday.smrbo.events.accounting.ItemMovedFromVisitation;
import dk.nuuday.smrbo.events.accounting.ItemMovedStatusChange;
import dk.nuuday.smrbo.events.accounting.ItemReceivedFromCentralStock;
import dk.nuuday.smrbo.events.accounting.ItemReceivedFromPartner;
import dk.nuuday.smrbo.events.accounting.ItemReceivedFromStore;
import dk.nuuday.smrbo.events.accounting.ItemReceivedRepairedFromRepCenter;
import dk.nuuday.smrbo.events.accounting.ItemRecoveredFromDisappeared;
import dk.nuuday.smrbo.events.accounting.ItemRecoveredFromReturnedToCentralStock;
import dk.nuuday.smrbo.events.accounting.ItemRecoveredFromStolen;
import dk.nuuday.smrbo.events.accounting.ItemRemovedAfterStockCount;
import dk.nuuday.smrbo.events.accounting.ItemReplacedByAndReceivedFromRepCenter;
import dk.nuuday.smrbo.events.accounting.ItemReturnedToCentralStock;
import dk.nuuday.smrbo.events.accounting.ItemReturnedToPartner;
import dk.nuuday.smrbo.events.accounting.ItemSentToRepCenter;
import dk.nuuday.smrbo.events.accounting.ItemSentToStore;
import dk.nuuday.smrbo.events.accounting.ItemSentToTerminalGraveyard;
import dk.nuuday.smrbo.events.accounting.ItemStolen;
import dk.nuuday.smrbo.events.accounting.ItemUsedInternally;
import dk.nuuday.smrbo.events.accounting.ItemValueWriteDown;
import dk.nuuday.smrbo.events.accounting.MissingItemReturnedAfterStockCount;
import dk.nuuday.smrbo.events.accounting.RentedItemReturnedByRetailCustomer;
import dk.nuuday.smrbo.events.accounting.SoldItemHandedToRetailCustomer;
import dk.nuuday.smrbo.events.accounting.SoldItemReturnedByRetailCustomer;
import dk.nuuday.smrbo.events.accounting.UnknownItemAddedAfterStockCount;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.returns.ItemReturnEnums;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.ItemGroupRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Comparator;

import static dk.nuuday.smrbo.stock.model.StatusType.*;
import static dk.nuuday.smrbo.stock.model.item.ItemEventType.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class AccountingEventService {
    private final ItemGroupRepository itemGroupRepository;
    public static final String ACCOUNTING_KAFKA_TOPIC = "accounting";
    private final KafkaTemplate<String, AbstractAccountingEvent> kafkaTemplate;
    private final ItemDetailsRepository itemDetailsRepository;
    private final StockItemRepository stockItemRepository;

    public void handleItemAdd(@NotNull StockItem stockItem, @NotNull ItemEventType eventType) {
        log.info("Handling item add for stock item id {} with itemNumber {} and eventType {}", stockItem.getId(), stockItem.getItemNumber(), eventType);

        AbstractAccountingEvent event = switch (eventType) {
            case ITEM_RECEIVED_FROM_STORE -> new ItemReceivedFromStore();
            case ITEM_RECEIVED_FROM_REPAIR_CENTER, ITEM_REPLACED_BY_AND_RECEIVED_FROM_REP_CENTER ->
                new ItemReplacedByAndReceivedFromRepCenter();
            case ITEM_RECEIVED_FROM_PARTNER -> new ItemReceivedFromPartner();
            case INVENTORY_COUNT_ITEM_ADDED -> new UnknownItemAddedAfterStockCount();
            case ITEM_RECEIVED_FROM_SUPPLIER -> new ItemReceivedFromCentralStock();
            default -> new ItemAdHocAddedToStock();
        };

        setCommonFields(stockItem, event);

        log.info("Item add resulted in accounting event: {}", event);
        kafkaTemplate.send(ACCOUNTING_KAFKA_TOPIC, event);
    }

    public void handleItemRemove(@NotNull StockItem stockItem, @NotNull ItemEventType eventType) {
        log.info("Handling item remove for stock item id {} with itemNumber {} and eventType {}", stockItem.getId(), stockItem.getItemNumber(), eventType);

        AbstractAccountingEvent event = null;

        if (eventType == INVENTORY_COUNT_ITEM_REMOVED) {
            event = new ItemRemovedAfterStockCount();
        }

        if (event != null) {
            setCommonFields(stockItem, event);

            log.info("Item remove resulted in accounting event: {}", event);
            kafkaTemplate.send(ACCOUNTING_KAFKA_TOPIC, event);
        }
    }

    public void handleItemStatusChange(@NotNull StockItem stockItem, @NotNull StatusType fromStatus, @NotNull StatusType status, ItemEventType changeEvent, @Nullable ItemReturnEnums.ReturnEquipmentType equipmentType) {

        log.info("Handling item status change from {} to {} for stock item id {} with itemNumber {}", fromStatus, status, stockItem.getId(), stockItem.getItemNumber());

        AbstractAccountingEvent event;

        if (fromStatus == VISITATION && (status == IMPERFECT || status == DEMO)) {
            event = handleMoveFromVisitation(stockItem);
        } else if(fromStatus != VISITATION && status == IMPERFECT) {
            event = new ItemDeterminedImperfect();
        } else if(fromStatus != VISITATION && status == DEMO) {
            event = new ItemMovedStatusChange();
        } else if(fromStatus == VISITATION && status == PENDING_SHIPMENT) {
            event = handleMoveFromVisitation(stockItem);
        } else if (changeEvent == ITEM_SENT_TO_TERMINAL_GRAVEYARD) {
            event = new ItemSentToTerminalGraveyard();
        } else if (changeEvent == INVENTORY_COUNT_ITEM_ADDED) {
            event = new MissingItemReturnedAfterStockCount();
        }
        else {

            event = switch (status) {
                case RETURNED_TO_CENTRAL_STOCK -> new ItemReturnedToCentralStock();
                case HANDED_TO_CUSTOMER -> new SoldItemHandedToRetailCustomer();
                case SELLABLE -> getSellableEvent(stockItem, fromStatus,changeEvent);
                case SENT_TO_OTHER_STORE -> new ItemSentToStore();
                case STOLEN -> new ItemStolen();
                case DISCARDED -> new ItemDiscarded();
                case DISAPPEARED -> new ItemDeterminedMissing();
                case RETURNED_TO_PARTNER -> new ItemReturnedToPartner();
                case USED_INTERNALLY -> new ItemUsedInternally();
                case SENT_TO_REPAIR_CENTER -> new ItemSentToRepCenter();
                case VISITATION -> handleReturnItem(stockItem);
                default -> null;
            };
        }

        if (event != null) {

            setCommonFields(stockItem, event);

            var itemDetailsOptional = itemDetailsRepository.findFirstByItemNumber(stockItem.getItemNumber());
            if(itemDetailsOptional.isPresent()) {
                var itemDetails = itemDetailsOptional.get();

                if (equipmentType == ItemReturnEnums.ReturnEquipmentType.RENTED){
                    var stockItemEvents = stockItem.getItemEvents();
                    if(!stockItemEvents.isEmpty()) {
                        for (StockItemEvent stockEvent : stockItemEvents) {
                            if (stockEvent.getEvent() == RENTED_ITEM_RETURNED_BY_CUSTOMER){
                                event.setTertiaryEventKey(String.valueOf(stockEvent.getKey()));
                                event.setTertiaryEventValue(stockEvent.getValue());
                            }
                        }
                    }
                }

                if (equipmentType != ItemReturnEnums.ReturnEquipmentType.RENTED) {
                    if (fromStatus == VISITATION && !(status == SELLABLE || status == IMPERFECT || status == DEMO || status == PENDING_SHIPMENT)) {
                        event.setCurrentValue(BigDecimal.valueOf(0));
                        event.setItemCost((itemDetails.getCostPrice()));
                    }
                    else if( fromStatus == VISITATION && (status == SELLABLE || status == IMPERFECT || status == DEMO || status == PENDING_SHIPMENT)) {
                        var stockItemEvents = stockItem.getItemEvents();
                        if(!stockItemEvents.isEmpty()){
                            for(StockItemEvent stockEvent: stockItemEvents) {
                                if(stockEvent.getEvent() == OWNED_ITEM_RETURNED_BY_CUSTOMER){
                                    event.setTertiaryEventKey("QUOTE_ITEM_ID");
                                    event.setTertiaryEventValue(stockEvent.getTertiaryValue());
                                    break;
                                }
                            }
                        }
                    }
                }
                if (fromStatus == DEMO && status == SELLABLE) {
                    event.setItemCost(BigDecimal.ZERO);
                    event.setCurrentValue(itemDetails.getCostPrice());
                }
                if (REMOVE_STATUSES.contains(fromStatus) && status == DEMO) {
                    event.setCurrentValue(itemDetails.getCostPrice());
                    event.setItemCost(itemDetails.getCostPrice());
                }
                if (fromStatus == SELLABLE){
                    if(status == DEMO){
                        event.setCurrentValue(BigDecimal.ZERO);
                        event.setItemCost(BigDecimal.ZERO);
                    }
                    else if(status == IMPERFECT){
                        event.setCurrentValue(itemDetails.getCostPrice());
                        event.setItemCost(BigDecimal.ZERO);
                    }
                }
            }
            log.info("Status change resulted in accounting event: {}", event);
            kafkaTemplate.send(ACCOUNTING_KAFKA_TOPIC, event);
        }
    }

    public void handleItemWriteDown(@NotNull StockItem item, BigDecimal oldValue, CostCenterType costCenter) {
        log.info("Handling item write down for stock item id {} with itemNumber {}, oldValue {}", item.getId(), item.getItemNumber(), oldValue);

        AbstractAccountingEvent event = ItemValueWriteDown.builder()
            .oldItemCost(oldValue)
            .costCenter(costCenter)
            .build();

        setCommonFields(item, event);

        log.info("Item write down resulted in accounting event: {}", event);
        kafkaTemplate.send(ACCOUNTING_KAFKA_TOPIC, event);
    }

    public AbstractAccountingEvent handleReturnItem(@NotNull StockItem stockItem) {
        log.info("Handling return item for stock item id {} with itemNumber {}", stockItem.getId(), stockItem.getItemNumber());

        var itemReturnEvent = stockItem.getItemEvents().stream()
            .filter(stockItemEvent -> stockItemEvent.getEvent().equals(OWNED_ITEM_RETURNED_BY_CUSTOMER)
                || stockItemEvent.getEvent().equals(RENTED_ITEM_RETURNED_BY_CUSTOMER))
            .max(Comparator.comparing(StockItemEvent::getId));
        if (itemReturnEvent.isEmpty()) {
            log.info("No return event found for stock item id {} with itemNumber {}", stockItem.getId(), stockItem.getItemNumber());
            return null;
        }

        AbstractAccountingEvent event;

        if (itemReturnEvent.get().getEvent() == OWNED_ITEM_RETURNED_BY_CUSTOMER) {
            event = new SoldItemReturnedByRetailCustomer();
        } else {
            event = new RentedItemReturnedByRetailCustomer();
        }

        setCommonFields(stockItem, event);

        log.info("Return item resulted in accounting event: {}", event);
        return event;
    }

    private AbstractAccountingEvent getSellableEvent(@NotNull StockItem stockItem, @NotNull StatusType fromStatus , ItemEventType changeEvent) {
        return switch (fromStatus) {
            case VISITATION -> handleMoveFromVisitation(stockItem);
            case SENT_TO_REPAIR_CENTER -> new ItemReceivedRepairedFromRepCenter();
            case SENT_TO_OTHER_STORE -> new ItemReceivedFromStore();
            case DEMO -> new ItemMovedStatusChange();
            case USED_INTERNALLY -> new ItemMovedFromUsedInternally();
            case HANDED_TO_CUSTOMER -> changeEvent.equals( ITEM_RECEIVED_FROM_SUPPLIER )? new ItemReceivedFromCentralStock() : new ItemMovedFromHandedToCustomer();
            case DISCARDED -> changeEvent.equals( ITEM_RECEIVED_FROM_SUPPLIER )? new ItemReceivedFromCentralStock() :  new ItemMovedFromDiscarded();
            case RETURNED_TO_PARTNER -> changeEvent.equals( ITEM_RECEIVED_FROM_SUPPLIER )? new ItemReceivedFromCentralStock() : new  ItemReceivedFromPartner();
            case RETURNED_TO_CENTRAL_STOCK -> changeEvent.equals(MANUAL_CHANGE_EVENT)  ? new ItemRecoveredFromReturnedToCentralStock() : new ItemReceivedFromCentralStock();
            case DISAPPEARED -> changeEvent.equals( ITEM_RECEIVED_FROM_SUPPLIER )? new ItemReceivedFromCentralStock() : new ItemRecoveredFromDisappeared();
            case STOLEN -> changeEvent.equals( ITEM_RECEIVED_FROM_SUPPLIER )? new ItemReceivedFromCentralStock() : new ItemRecoveredFromStolen();
            default -> null;
        };
    }

    public AbstractAccountingEvent handleMoveFromVisitation(@NotNull StockItem stockItem) {
        log.info("Handling item in case of move from visitation to sellable for stock item id {} with itemNumber {}", stockItem.getId(), stockItem.getItemNumber());

        AbstractAccountingEvent event;

        var itemDetailsOptional = itemDetailsRepository.findFirstByItemNumber(stockItem.getItemNumber());
        if (itemDetailsOptional.isPresent()) {
            var itemDetails = itemDetailsOptional.get();
            log.info("Item is added back to stock, setting current value to {}", itemDetails.getCostPrice());
            stockItem.setCurrentValue(itemDetails.getCostPrice());
            stockItem.setFinancialCurrentValue(itemDetails.getCostPrice());
            stockItemRepository.save(stockItem);

            event = new ItemMovedFromVisitation();
            setCommonFields(stockItem, event);

            log.info("Move from visitation in accounting event: {}", event);
            return event;
        } else {
            log.error("Item details not found for item number {}", stockItem.getItemNumber());
            return null;
        }
    }

    public void handleItemFromVisitation(@NotNull StockItem stockItem){

        log.info("Handling item from VISITATION for stock item id {} with itemNumber {}", stockItem.getId(), stockItem.getItemNumber());

        AbstractAccountingEvent event = new HandledFromVisitation();

        var itemDetailsOptional = itemDetailsRepository.findFirstByItemNumber(stockItem.getItemNumber());
        if (itemDetailsOptional.isPresent()) {
            var itemDetails = itemDetailsOptional.get();
            setCommonFields(stockItem, event);
            event.setItemCost(itemDetails.getCostPrice());
            kafkaTemplate.send(ACCOUNTING_KAFKA_TOPIC, event);
            log.info("Move from visitation in accounting event: {}", event);
        } else {
            log.error("Item details not found for item number {}", stockItem.getItemNumber());
        }
    }

    private void setCommonFields(@NotNull final StockItem stockItem, @NotNull final AbstractAccountingEvent event) {
        event.setStockItemId(stockItem.getId());
        event.setItemNumber(stockItem.getItemNumber());
        event.setStoreId(stockItem.getStoreId());
        if(event.equals(new ItemMovedFromUsedInternally())) {
            event.setItemCost(stockItem.getCostPrice());
            log.info("event ItemCost {}", event.getItemCost());
        } else {
            event.setItemCost(stockItem.getCurrentValue());
        }
        event.setStatus(stockItem.getStatus().name());

        if (stockItem.getItemDetails() != null && !stockItem.getItemDetails().isEmpty()) {
            event.setSerialDetailType(stockItem.getItemDetails().get(0).getDetail().name());
            event.setSerialDetailValue(stockItem.getItemDetails().get(0).getValue());
        } else {
            event.setSerialDetailType(ItemDetailType.NONE.name());
        }
        if(event instanceof HandledFromVisitation){
            event.setCurrentValue(BigDecimal.valueOf(0));
        }else {
            event.setCurrentValue(stockItem.getFinancialCurrentValue());
        }

        final var latestEvent = getLatestEvent(stockItem);
        if (latestEvent != null) {
            event.setEventKey(latestEvent.getKey().name());
            event.setEventValue(latestEvent.getValue());
            event.setSecondaryEventKey(latestEvent.getSecondaryKey() != null ? latestEvent.getSecondaryKey().name() : null);
            event.setSecondaryEventValue(latestEvent.getSecondaryValue());
            event.setTertiaryEventKey(latestEvent.getTertiaryKey() !=null ? latestEvent.getTertiaryKey().name() : null);
            event.setTertiaryEventValue(latestEvent.getTertiaryValue());
            event.setCreatedBy(latestEvent.getCreatedBy());
        }
    }

    @Nullable
    private StockItemEvent getLatestEvent(@NotNull final StockItem stockItem) {
        return stockItem.getItemEvents().stream()
            .min((o1, o2) -> {
                if (o1.getId() == null) {
                    return -1;
                }
                if (o2.getId() == null) {
                    return -1;
                }
                return o2.getId().compareTo(o1.getId());
            })
            .orElse(null);
    }

}
