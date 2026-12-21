package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.model.StatusType;

import java.util.HashMap;
import java.util.Map;

import static dk.nuuday.smrbo.stock.model.StatusType.*;

public enum ItemEventTypeWithCondition {

    INVENTORY_COUNT_ITEM_ADDED {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return createEvent("UnknownItemAddedAfterStockCount", false);
        }
    },
    INVENTORY_COUNT_ITEM_REMOVED {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return checkMultipleConditions( stockItemEvent,
                Map.of(
                    PENDING_SHIPMENT,Map.of(DISAPPEARED ,createEvent("ItemRemovedAfterStockCount", 0))),
                createEvent("ItemRemovedAfterStockCount", true));
        }
    },
    ITEM_COLLECTED_IN_STORE {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return checkMultipleConditions( stockItemEvent,
                Map.of(
                    IMPERFECT,Map.of(HANDED_TO_CUSTOMER ,createEvent("SoldItemHandedToRetailCustomer", 0))),
                createEvent("SoldItemHandedToRetailCustomer", true));
        }
    },
    ITEM_DISCARDED {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return createEvent("", true);//Not found
        }
    },
    ITEM_IMPORTED_FROM_BUTLER {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return createEvent("UnknownItemAddedAfterStockCount", false);
        }
    },

    ITEM_MOVED_TO_IN_STORE_STOCK {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return createEvent("", 0);//Not found
        }
    },

    ITEM_MOVED_TO_RESERVATION_SHELF {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return createEvent("", 0);//Not found
        }
    },

    ITEM_MOVED_TO_VISITATION {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return createEvent("", 0);//Not found and add condition for reason
        }
    },

    ITEM_RECEIVED_FROM_PARTNER {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            Map<StatusType, Map<StatusType, Map<String, Object>>> conditionMap = new HashMap<>();
            conditionMap.put(SENT_TO_OTHER_STORE,Map.of(SELLABLE ,createEvent("ItemReceivedFromStore", false)));
            conditionMap.put(VISITATION,Map.of(SELLABLE ,createEvent("ItemMovedFromVisitation", false)));
            conditionMap.put(null,Map.of(
                DEMO ,createEvent("ItemReceivedFromPartner", false),
                SELLABLE ,createEvent("ItemReceivedFromPartner", false)));

            return checkMultipleConditions( stockItemEvent,conditionMap, createEvent("", false));
        }
    },

    ITEM_RECEIVED_FROM_REPAIR_CENTER {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return checkMultipleConditions( stockItemEvent,
                Map.of(
                    SENT_TO_REPAIR_CENTER,Map.of(
                        DISCARDED ,createEvent("ItemDiscarded", 0),
                        RETURNED_TO_CENTRAL_STOCK ,createEvent("ItemReturnedToCentralStock", 0),
                        SELLABLE ,createEvent("ItemReceivedRepairedFromRepCenter", false),
                        USED_INTERNALLY ,createEvent("ItemUsedInternally", 0)
                    )
                ),
                createEvent("", false));
        }
    },

    ITEM_RECEIVED_FROM_STORE {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {   Map<StatusType, Map<StatusType, Map<String, Object>>> conditionMapItemReceviedFromStore = new HashMap<>();
            conditionMapItemReceviedFromStore.put( RETURNED_TO_CENTRAL_STOCK, Map.of(
                DEMO, createEvent("ItemMovedStatusChange", false)));
            conditionMapItemReceviedFromStore.put(SENT_TO_OTHER_STORE, Map.of(
                DEMO, createEvent("ItemMovedStatusChange", false),
                SELLABLE, createEvent("ItemReceivedFromStore", false) ));
            conditionMapItemReceviedFromStore.put(null,Map.of(SELLABLE ,createEvent("ItemReceivedFromStore", false)));

            return checkMultipleConditions( stockItemEvent, conditionMapItemReceviedFromStore , createEvent("", false));
        }
    },

    ITEM_RECEIVED_FROM_SUPPLIER {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            Map<StatusType, Map<StatusType, Map<String, Object>>> conditionMap = new HashMap<>();
            conditionMap.put(SENT_TO_OTHER_STORE, Map.of(SELLABLE, createEvent("ItemReceivedFromStore", false)));
            conditionMap.put(SENT_TO_REPAIR_CENTER, Map.of(SELLABLE, createEvent("ItemReceivedRepairedFromRepCenter", false)));
            conditionMap.put(USED_INTERNALLY, Map.of(SELLABLE, createEvent("ItemMovedFromUsedInternally", false)));
            conditionMap.put(VISITATION, Map.of(SELLABLE, createEvent("ItemMovedFromVisitation", false)));
            conditionMap.put(HANDED_TO_CUSTOMER, Map.of(SELLABLE, createEvent("ItemReceivedFromCentralStock", false)));
            conditionMap.put(DISCARDED, Map.of(SELLABLE, createEvent("ItemReceivedFromCentralStock", false)));
            conditionMap.put(null,Map.of(
                DEMO ,createEvent("ItemReceivedFromCentralStock", false),
                SELLABLE ,createEvent("ItemReceivedFromCentralStock", false)));
            return checkMultipleConditions( stockItemEvent,conditionMap, createEvent("", false));
        }
    },

    ITEM_REPLACED_BY_AND_RECEIVED_FROM_REP_CENTER {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return createEvent("ItemReplacedByAndReceivedFromRepCenter", false);
        }
    },

    ITEM_RETURNED_TO_CENTRAL_STOCK {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return checkMultipleConditions( stockItemEvent,
                Map.of(
                    DEMO,Map.of(RETURNED_TO_CENTRAL_STOCK ,createEvent("ItemReturnedToCentralStock", 0)),
                    PENDING_SHIPMENT,Map.of(RETURNED_TO_CENTRAL_STOCK ,createEvent("ItemReturnedToCentralStock", 0)),
                    VISITATION,Map.of(RETURNED_TO_CENTRAL_STOCK ,createEvent("ItemReturnedToCentralStock", 0))
                ),
                createEvent("ItemReturnedToCentralStock", true));
        }
    },

    ITEM_RETURNED_TO_SUPPLIER {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return checkMultipleConditions( stockItemEvent,
                Map.of(
                    PENDING_SHIPMENT,Map.of(RETURNED_TO_CENTRAL_STOCK ,createEvent("ItemReturnedToCentralStock", 0)),
                    RETURNED_TO_CENTRAL_STOCK,Map.of(RETURNED_TO_CENTRAL_STOCK ,createEvent("ItemReturnedToCentralStock", 0)),
                    SELLABLE,Map.of(RETURNED_TO_CENTRAL_STOCK ,createEvent("ItemReturnedToCentralStock", 0))
                ),
                createEvent("ItemReturnedToCentralStock", true));
        }
    },

    ITEM_SENT_TO_REPAIR_CENTER {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return checkMultipleConditions( stockItemEvent,
                Map.of(
                    PENDING_SHIPMENT,Map.of(SENT_TO_REPAIR_CENTER ,createEvent("ItemSentToRepCenter", 0)),
                    SENT_TO_OTHER_STORE,Map.of(SENT_TO_REPAIR_CENTER ,createEvent("ItemSentToRepCenter", 0)),
                    VISITATION,Map.of(SENT_TO_REPAIR_CENTER ,createEvent("ItemSentToRepCenter", 0))
                ),
                createEvent("ItemSentToRepCenter", false));
        }
    },

    ITEM_SENT_TO_STORE {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return checkMultipleConditions( stockItemEvent,
                Map.of(
                    VISITATION,Map.of(SENT_TO_OTHER_STORE ,createEvent("ItemSentToStore", 0))
                ),
                createEvent("ItemSentToStore", true));
        }
    },

    ITEM_SENT_TO_TERMINAL_GRAVEYARD {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return checkMultipleConditions( stockItemEvent,
                Map.of(
                    IMPERFECT,Map.of(DISCARDED ,createEvent("ItemSentToTerminalGraveyard", 0)),
                    PENDING_SHIPMENT,Map.of(DISCARDED ,createEvent("ItemSentToTerminalGraveyard", 0)),
                    VISITATION,Map.of(DISCARDED ,createEvent("ItemSentToTerminalGraveyard", 0))
                ),
                createEvent("ItemSentToTerminalGraveyard", true));
        }
    },

    ITEM_VALUE_WRITE_DOWN {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return createEvent("ItemValueWriteDown", true);
        }
    },

    MANUAL_CHANGE_EVENT {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            Map<StatusType, Map<StatusType, Map<String, Object>>> conditionMap = new HashMap<>();
            conditionMap.put(DEMO, Map.of(DISAPPEARED, createEvent("ItemDeterminedMissing", true),
                DISCARDED,createEvent("ItemDiscarded", true),
                RETURNED_TO_CENTRAL_STOCK,createEvent("ItemReturnedToCentralStock", true),
                RETURNED_TO_PARTNER,createEvent("ItemReturnedToPartner", true),
                SELLABLE,createEvent("ItemMovedStatusChange", false),
                STOLEN,createEvent("ItemStolen", true),
                USED_INTERNALLY,createEvent("ItemUsedInternally", true)));

            conditionMap.put(DISAPPEARED, Map.of(DEMO, createEvent("ItemMovedStatusChange", false)));

            conditionMap.put(DISCARDED, Map.of(DEMO, createEvent("ItemMovedStatusChange", false),
                DISCARDED,createEvent("ItemDiscarded", 0 )));
            conditionMap.put(HANDED_TO_CUSTOMER, Map.of(DEMO, createEvent("ItemMovedStatusChange", false),
                DISCARDED,createEvent("ItemDiscarded", true )));

            conditionMap.put(IMPERFECT, Map.of(DEMO, createEvent("ItemMovedStatusChange", 0),
                DISAPPEARED, createEvent("ItemDeterminedMissing", 0),
                DISCARDED,createEvent("ItemDiscarded", true),
                RETURNED_TO_PARTNER,createEvent("ItemReturnedToPartner", 0),
                STOLEN,createEvent("ItemStolen", true),
                USED_INTERNALLY,createEvent("ItemUsedInternally", true)));

            conditionMap.put(PENDING_SHIPMENT, Map.of(DISAPPEARED, createEvent("ItemDeterminedMissing", 0),
                DISCARDED,createEvent("ItemDiscarded", 0),
                RETURNED_TO_CENTRAL_STOCK,createEvent("ItemReturnedToCentralStock", true),
                RETURNED_TO_PARTNER,createEvent("ItemReturnedToPartner", 0),
                USED_INTERNALLY,createEvent("ItemUsedInternally", 0)));

            conditionMap.put(RESERVED, Map.of(DISAPPEARED, createEvent("ItemDeterminedMissing", true),
                DISCARDED,createEvent("ItemDiscarded", true),
                RETURNED_TO_PARTNER,createEvent("ItemReturnedToPartner", true),
                USED_INTERNALLY,createEvent("ItemUsedInternally", true)));

            conditionMap.put(RETURNED_TO_CENTRAL_STOCK, Map.of(DEMO, createEvent("ItemMovedStatusChange", false)));

            conditionMap.put(SELLABLE, Map.of(DEMO, createEvent("ItemMovedStatusChange", 0),
                DISAPPEARED, createEvent("ItemDeterminedMissing", true),
                DISCARDED,createEvent("ItemDiscarded", true),
                RETURNED_TO_CENTRAL_STOCK,createEvent("ItemReturnedToCentralStock", true),
                RETURNED_TO_PARTNER,createEvent("ItemReturnedToPartner", true),
                STOLEN,createEvent("ItemStolen", true),
                USED_INTERNALLY,createEvent("ItemUsedInternally", 0)));

            conditionMap.put(SENT_TO_OTHER_STORE, Map.of(SELLABLE, createEvent("ItemReceivedFromStore", false),
                DISCARDED,createEvent("ItemDiscarded", true )));

            conditionMap.put(SENT_TO_REPAIR_CENTER, Map.of(SELLABLE, createEvent("ItemReceivedRepairedFromRepCenter", false)));

            conditionMap.put(USED_INTERNALLY, Map.of(DEMO, createEvent("ItemMovedStatusChange", false),
                SELLABLE, createEvent("ItemMovedFromUsedInternally", false)));

            conditionMap.put(VISITATION, Map.of(DISAPPEARED, createEvent("ItemDeterminedMissing", 0),
                DISCARDED,createEvent("ItemDiscarded", 0),
                IMPERFECT,createEvent("ItemDeterminedImperfect", 0),
                RETURNED_TO_PARTNER,createEvent("ItemReturnedToPartner", 0),
                SELLABLE,createEvent("ItemMovedFromVisitation", false),
                STOLEN,createEvent("ItemStolen", 0),
                USED_INTERNALLY,createEvent("ItemUsedInternally", 0)));

            conditionMap.put(null, Map.of(DEMO, createEvent("ItemReceivedFromCentralStock", false),
                IMPERFECT, createEvent("ItemReceivedFromCentralStock", false),
                SELLABLE, createEvent("ItemReceivedFromCentralStock", false)));

            return checkMultipleConditions( stockItemEvent,conditionMap, createEvent("", true));
        }
    },

    OTHER_EVENTS {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return createEvent("SoldItemHandedToRetailCustomer", 0);
        }
    },

    OWNED_ITEM_RETURNED_BY_CUSTOMER {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return createEvent("", false);
        }
    },

    RENTED_ITEM_RETURNED_BY_CUSTOMER {
        @Override
        public Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent)
        {
            return createEvent("", false);
        }
    };

    public abstract Map<String,Object> getEventAndFinancialImpactType(StockItemEvent stockItemEvent);


    private static Map<String, Object> createEvent(String event, Object isCredit) {
        Map<String, Object> returnEventAndIsCredit = new HashMap<>();
        returnEventAndIsCredit.put("event", event);
        returnEventAndIsCredit.put("isCredit", isCredit);
        return returnEventAndIsCredit;
    }

    private static Map<String, Object> checkMultipleConditions(StockItemEvent stockItemEvent, Map<StatusType, Map<StatusType, Map<String, Object>>> conditionMap, Map<String, Object> defaultEvent)
    {   StatusType fromStatus = stockItemEvent.getFromStatus();
        StatusType toStatus = stockItemEvent.getToStatus();
        if (conditionMap.containsKey(fromStatus) && conditionMap.get(fromStatus) != null) {
            Map<StatusType, Map<String, Object>> nestedMap =  conditionMap.get(fromStatus);
            return nestedMap.getOrDefault(toStatus, defaultEvent);
        }
        return defaultEvent;
    }
}
