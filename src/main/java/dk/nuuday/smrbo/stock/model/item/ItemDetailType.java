package dk.nuuday.smrbo.stock.model.item;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Information about item detail type.")
public enum ItemDetailType {
    IMEI, IMEI2, ICCID, SERIALNO, MAC_ADDRESS, NONE
}
