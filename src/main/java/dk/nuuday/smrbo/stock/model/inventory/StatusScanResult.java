package dk.nuuday.smrbo.stock.model.inventory;

public enum StatusScanResult {
    SCAN_SERIAL_NO,
    SCAN_IMEI_NO,
    UNKNOWN_ITEM,
    UNKNOWN_IMEI,
    UNKNOWN_EAN,
    UNEXPECTED_ITEM,
    NOT_PART_OF_STATUS,
    ITEM_COUNTED,
    ITEM_ALREADY_SCANNED,
    EXPECTED_QUANTITY_EXCEEDED,
    INVALID_IMEI
}
