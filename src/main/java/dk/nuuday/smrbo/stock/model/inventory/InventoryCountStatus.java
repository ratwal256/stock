package dk.nuuday.smrbo.stock.model.inventory;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor(force = true)
@AllArgsConstructor
public class InventoryCountStatus implements Serializable {
    @Schema(description = "The number of expected items", requiredMode = REQUIRED)
    private Integer expectedQuantity;
    @Schema(description = "The number of counted items", requiredMode = REQUIRED)
    private Integer countedQuantity;
    @Schema(description = "The number of items still missing", requiredMode = REQUIRED)
    private Integer missingQuantity;
    @Schema(description = "The number of items adjusted", requiredMode = REQUIRED)
    private Integer adjustedQuantity;
}
