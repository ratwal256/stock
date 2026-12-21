package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Schema(description = "Request to add non serial items to the local stock of a store.")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateStatusNonSerialItemRequest implements Serializable {
    @Schema(description = "Store id.", example = "7878", requiredMode = REQUIRED)
    private @NotNull Integer storeId;
    @Schema(description = "The item number for this item", example = "602772", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "Item Count", requiredMode = REQUIRED, example = "4")
    private @Min(value = 1) Integer itemCount;
    @Schema(description = "The from status of stock", requiredMode = REQUIRED, example = "SELLABLE")
    private StatusType fromStatus;
    @Schema(description = "The to status of stock", requiredMode = REQUIRED, example = "STOLEN")
    private StatusType toStatus;
    @Schema(description = "The type of reference number to track this event", requiredMode = REQUIRED, example = "SHIPMENT_ID")
    private @NotNull ItemEventKeyType eventKey;
    @Schema(description = "The reference number to track this event", requiredMode = REQUIRED, example = "100")
    private @NotNull String eventValue;
    @Schema(description = "The type of event", requiredMode = NOT_REQUIRED, example = "OTHER_EVENTS")
    private ItemEventType event;
    @Schema(description = "Optional new location of the item", requiredMode = NOT_REQUIRED)
    private LocationType location;
    @Schema(description = "Optional new store id for the items", example = "7878", requiredMode = NOT_REQUIRED)
    private Integer toStoreId;
}
