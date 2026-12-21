package dk.nuuday.smrbo.stock.model.replenisment;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class AutomaticReplenishmentStoreUpdate implements Serializable {
    @Schema(description = "The storeId", example = "7878", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "The minimum stock level for this itemNumber in this store", example = "10", requiredMode = NOT_REQUIRED)
    private Integer minimumStock;
    @Schema(description = "Enable automatic adjustment for itemNumber in this store", example = "true", requiredMode = NOT_REQUIRED)
    private Boolean automaticAdjustment;
}
