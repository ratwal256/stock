package dk.nuuday.smrbo.stock.model.reservations;

import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.item.ShipmentItemStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StorePickupOrderItem implements Serializable {
    @Schema(description = "The IRIS item number", example = "600631", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "The EAN number", example = "5702015596319", requiredMode = REQUIRED)
    private String ean;
    @Schema(description = "The item description", example = "iPhone 14", requiredMode = REQUIRED)
    private String description;
    @Schema(description = "Number of items ordered", example = "1", requiredMode = REQUIRED)
    private Integer quantity;
    @Schema(description = "Number of items in stock", example = "10", requiredMode = REQUIRED)
    private Integer inStock;
    @Schema(description = "Status of the specific item", example = "CREATED", requiredMode = REQUIRED)
    private ShipmentItemStatus status;
    @Schema(description = "Information about serial type", example = "IMEI", requiredMode = REQUIRED)
    private ItemDetailType serialType;
    @Schema(description = "Serial details of the item is scanned")
    private SerialDetail serialDetail;
    @Schema(description = "If status is CANCEL_CREATED this will be the destination where the item should be sent to")
    private Destination destination;
    @Schema(description = "Item reference used to distinguish it from other items with the same item number within the same order")
    private String reference;
}
