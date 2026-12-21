package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.stock.model.stock.LocationType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UpdateItemRequest {

    @Schema(description = "Optional store id.", example = "7878", requiredMode = REQUIRED)
    private @NotNull Integer storeId;
    @Schema(description = "Details about the item", requiredMode = REQUIRED)
    private @Valid Item item;
    @Schema(description = "The event (reason) to add this item to stock", requiredMode = REQUIRED, example = "ITEM_RECEIVED_FROM_SUPPLIER")
    private @NotNull ItemEventType event;
    @Schema(description = "reason for the event", requiredMode = REQUIRED, example = "broken")
    private String reason;
    @Schema(description = "The locationType of the item", requiredMode = REQUIRED, example = "IN_STORE")
    private LocationType locationType;
}
