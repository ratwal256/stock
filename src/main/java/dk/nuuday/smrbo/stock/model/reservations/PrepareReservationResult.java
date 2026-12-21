package dk.nuuday.smrbo.stock.model.reservations;

public enum PrepareReservationResult {
    SUCCESS, INTERNAL_ERROR, UNKNOWN_ITEM, ITEM_NOT_IN_RESERVATION, SCAN_IMEI_NO, ITEM_IN_OTHER_STORE, ITEM_NOT_SELLABLE, SCAN_SERIAL_NO
}
