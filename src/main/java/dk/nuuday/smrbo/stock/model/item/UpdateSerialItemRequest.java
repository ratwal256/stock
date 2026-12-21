package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UpdateSerialItemRequest {
    @Schema(description = "Details about the item", requiredMode = REQUIRED)
    private @Valid Item item;
    @Schema(description = "The status of stock", requiredMode = REQUIRED, example = "STOLEN")
    private @NotNull StatusType status;
    @Schema(description = "The type of reference number to track this event", requiredMode = REQUIRED, example = "SHIPMENT_ID")
    private @NotNull ItemEventKeyType eventKey;
    @Schema(description = "The reference number to track this event", requiredMode = REQUIRED, example = "100")
    private @NotNull String eventValue;
    @Schema(description = "Optional new location of the item", requiredMode = NOT_REQUIRED)
    private LocationType location;
    @Schema(description = "The type of event", requiredMode = NOT_REQUIRED, example = "OTHER_EVENTS")
    private ItemEventType event;
}
