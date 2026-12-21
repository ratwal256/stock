package dk.nuuday.smrbo.stock.model.replenisment;

import dk.nuuday.smrbo.model.shipping.DistributionKeyResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class AutomaticReplenishmentDetails implements Serializable {
    @Schema(description = "The item number of the item to be replenished", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "The distribution key to be used for the replenishment", requiredMode = REQUIRED)
    private DistributionKeyResponse distributionKey;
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
    @Schema(description = "Configuration created by user", requiredMode = REQUIRED)
    private String createdBy;
    @Schema(description = "Configuration updated by user", requiredMode = REQUIRED)
    private String updatedBy;
    @Schema(description = "Configuration created at", requiredMode = REQUIRED)
    private LocalDateTime createdAt;
    @Schema(description = "Configuration updated at", requiredMode = REQUIRED)
    private LocalDateTime updatedAt;
    @Schema(description = "Configuration for each store", requiredMode = REQUIRED)
    @Builder.Default
    private Map<UsageCategory, List<AutomaticReplenishmentStoreDetails>> stores = new TreeMap<>();
}
