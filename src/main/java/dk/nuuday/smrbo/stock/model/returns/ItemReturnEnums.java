package dk.nuuday.smrbo.stock.model.returns;

import io.swagger.v3.oas.annotations.media.Schema;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public class ItemReturnEnums {
    @Schema(description = "Information about the Equipment Type.", requiredMode = REQUIRED, example = "RENTED")
    public enum ReturnEquipmentType {
        OWNED, RENTED
    }

    @Schema(description = "Information about item return reason.", requiredMode = REQUIRED, example = "UPGRADE")
    public enum ReturnReason {
        CHANGE_OF_MIND,
        DISCONNECT,
        UPGRADE,
        FAULTY_ITEM,
        LEGACY_RETURN,
        LEGACY_EXCHANGE,
        IMEI_ERROR
    }

    @Schema(description = "Information about item return type.", requiredMode = REQUIRED, example = "SHIPMENT_TO_WAREHOUSE")
    public enum ReturnType {
        STORE_RETURN,
        SHIPMENT_TO_WAREHOUSE
    }

    @Schema(description = "Information about item return status.", requiredMode = REQUIRED, example = "TO_BE_SENT_TO_WAREHOUSE")
    public enum ReturnStatus {
        ACCEPTED_IN_STOCK,
        TRANSFERRED_TO_BACKOFFICE_CHECK,
        TO_BE_SENT_TO_WAREHOUSE,
        REJECTED
    }
}
