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
public class RemoveNonSerialItemRequest implements Serializable {
    @Schema(description = "Store id.", example = "7878", requiredMode = REQUIRED)
    private @NotNull Integer storeId;
    @Schema(description = "The item number for this item", example = "602772", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "Item Count", requiredMode = REQUIRED, example = "4")
    private @Min(value = 1) Integer itemCount;
    @Schema(description = "The status of stock", requiredMode = REQUIRED, example = "SELLABLE")
    private StatusType status;
    @Schema(description = "Event Type", requiredMode = REQUIRED, example = "MANUAL_CHANGE_EVENT")
    private @NotNull ItemEventType eventType;
    @Schema(description = "Comment for the event", requiredMode = NOT_REQUIRED, example = "Stolen from store")
    private @NotNull String comment;
}
