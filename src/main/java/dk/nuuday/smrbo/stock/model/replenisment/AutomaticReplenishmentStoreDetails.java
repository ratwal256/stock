package dk.nuuday.smrbo.stock.model.replenisment;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.Map;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class AutomaticReplenishmentStoreDetails implements Serializable {
    @Schema(description = "The storeId", example = "7878", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "The store name", example = "YouSee Lyngby", requiredMode = REQUIRED)
    private String storeName;
    @Schema(description = "The minimum stock level for this itemNumber in this store", example = "10", requiredMode = NOT_REQUIRED)
    private Integer minimumStock;
    @Schema(description = "Enable automatic adjustment for itemNumber in this store", example = "true", requiredMode = NOT_REQUIRED)
    private Boolean automaticAdjustment;
    @Schema(description = "The average weekly usage for this itemNumber in this store", example = "10", requiredMode = REQUIRED)
    private Integer averageWeeklyUsage;
    private Map<DayOfWeek, Integer> dailyMinimumStock;
    @Schema(description = "Configuration created by user", example = "user@nuuday.dk", requiredMode = REQUIRED)
    private String createdBy;
    @Schema(description = "Configuration updated by user", example = "user@nuuday.dk", requiredMode = REQUIRED)
    private String updatedBy;
    @Schema(description = "Configuration created at", example = "2021-01-01T00:00:00", requiredMode = REQUIRED)
    private LocalDateTime createdAt;
    @Schema(description = "Configuration updated at", example = "2021-01-01T00:00:00", requiredMode = REQUIRED)
    private LocalDateTime updatedAt;
    @JsonIgnore
    private UsageCategory usageCategory;
}
