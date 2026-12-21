package dk.nuuday.smrbo.stock.model.replenisment;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class AutomaticReplenishmentUpdate implements Serializable {
    @Schema(description = "The distribution key to be used for the replenishment", requiredMode = REQUIRED)
    private Long distributionKeyId;
    @Schema(description = "The default minimum stock level for this itemNumber", requiredMode = REQUIRED)
    private int defaultMinimumStock;
    @Schema(description = "The minimum count for high usage stores", requiredMode = NOT_REQUIRED)
    private Integer highUsageMinimumStock;
    @Schema(description = "The minimum count for medium usage stores", requiredMode = NOT_REQUIRED)
    private Integer mediumUsageMinimumStock;
    @Schema(description = "The minimum count for low usage stores", requiredMode = NOT_REQUIRED)
    private Integer lowUsageMinimumStock;
    @Schema(description = "Enable automatic adjustment for itemNumber", requiredMode = REQUIRED)
    private boolean defaultAutomaticAdjustment;
    @Schema(description = "Enable automatic adjustment for high usage stores", requiredMode = NOT_REQUIRED)
    private Boolean highUsageAutomaticAdjustment;
    @Schema(description = "Enable automatic adjustment for medium usage stores", requiredMode = NOT_REQUIRED)
    private Boolean mediumUsageAutomaticAdjustment;
    @Schema(description = "Enable automatic adjustment for low usage stores", requiredMode = NOT_REQUIRED)
    private Boolean lowUsageAutomaticAdjustment;
    private List<AutomaticReplenishmentStoreUpdate> stores = new ArrayList<>();
}
