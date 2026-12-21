package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.stock.model.StatusType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Schema(description = "Request to add an item to the local stock of a store.")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddItemRequest implements Serializable {
    @Schema(description = "Optional store id.", example = "7878", requiredMode = REQUIRED)
    private @NotNull Integer storeId;
    @Schema(description = "Details about the item", requiredMode = REQUIRED)
    private @Valid Item item;
    @Schema(description = "The event (reason) to add this item to stock", requiredMode = REQUIRED, example = "ITEM_RECEIVED_FROM_SUPPLIER")
    private @NotNull ItemEventType event;
    @Schema(description = "The type of reference number to track this event", requiredMode = REQUIRED, example = "SHIPMENT_ID")
    private @NotNull ItemEventKeyType eventKey;
    @Schema(description = "The reference number to track this event", requiredMode = REQUIRED, example = "100")
    private @NotEmpty String eventValue;

    @Schema(description = "The type of requisition number to track this event in secondaryKey", requiredMode = NOT_REQUIRED, example = "REQUISITION_NO")
    private ItemEventKeyType secondaryKey;
    @Schema(description = "The requisition number to track this event in secondaryValue", requiredMode = NOT_REQUIRED, example = "100")
    private  String secondaryValue;

    @Schema(description = "Item status", requiredMode = NOT_REQUIRED, example = "SELLABLE")
    private StatusType status;
}
