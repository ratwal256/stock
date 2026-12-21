package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.stock.model.StatusType;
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
public class AddNonSerialItemRequest implements Serializable {
    @Schema(description = "Store id.", example = "7878", requiredMode = REQUIRED)
    private @NotNull Integer storeId;
    @Schema(description = "The item number for this item", example = "602772", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "Item Count", requiredMode = REQUIRED, example = "4")
    private @Min(value = 1) Integer itemCount;
    @Schema(description = "Item status", requiredMode = NOT_REQUIRED, example = "SELLABLE")
    private StatusType status;
    @Schema(description = "Event Type", requiredMode = REQUIRED, example = "ITEM_MOVED_TO_IN_STORE_STOCK")
    private @NotNull ItemEventType event;
    @Schema(description = "The type of reference number to track this event", requiredMode = REQUIRED, example = "SHIPMENT_ID")
    private @NotNull ItemEventKeyType eventKey;
    @Schema(description = "The type of requisition number to track this event in secondaryKey", requiredMode = NOT_REQUIRED, example = "REQUISITION_NO")
    private ItemEventKeyType secondaryKey;
    @Schema(description = "The requisition number to track this event in secondaryValue", requiredMode = NOT_REQUIRED, example = "100")
    private  String secondaryValue;
    @Schema(description = "The reference number to track this event", requiredMode = REQUIRED, example = "100")
    private @NotNull String eventValue;
}
