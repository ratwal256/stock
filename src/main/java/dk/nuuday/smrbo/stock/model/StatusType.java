package dk.nuuday.smrbo.stock.model;

import java.util.List;

public enum StatusType {
    SELLABLE,
    DEMO,
    RESERVED,
    VISITATION,
    PENDING_SHIPMENT,
    BROKEN,
    IMPERFECT,
    STOLEN,
    DISAPPEARED,
    DISCARDED,
    HANDED_TO_CUSTOMER,
    RETURNED_TO_CENTRAL_STOCK,
    RETURNED_TO_PARTNER,
    SENT_TO_REPAIR_CENTER,
    SENT_TO_OTHER_STORE,
    USED_INTERNALLY;

    public static final List<StatusType> INCLUDE_IN_STATUS = List.of(StatusType.SELLABLE,
        StatusType.DEMO,
        StatusType.RESERVED,
        StatusType.IMPERFECT,
        StatusType.PENDING_SHIPMENT);

    public static final List<StatusType> REMOVE_STATUSES = List.of(StatusType.DISCARDED,
        StatusType.STOLEN,
        StatusType.DISAPPEARED,
        StatusType.USED_INTERNALLY,
        StatusType.HANDED_TO_CUSTOMER,
        StatusType.BROKEN,
        StatusType.RETURNED_TO_PARTNER,
        StatusType.SENT_TO_REPAIR_CENTER,
        StatusType.RETURNED_TO_CENTRAL_STOCK);
}
