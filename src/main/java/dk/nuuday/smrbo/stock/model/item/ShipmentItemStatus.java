package dk.nuuday.smrbo.stock.model.item;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Information about shipment status of Item.")
public enum ShipmentItemStatus {
    CREATED, ACCEPTED, REJECTED, DELAYED, RELEASED, CANCEL_CREATED, CANCELLED, SHIPPED, COLLECTED_IN_STORE, RESERVED
}
