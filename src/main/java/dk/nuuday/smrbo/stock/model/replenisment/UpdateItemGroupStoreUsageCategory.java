package dk.nuuday.smrbo.stock.model.replenisment;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;

@Data
@Builder
@NoArgsConstructor(force = true)
@AllArgsConstructor
public class UpdateItemGroupStoreUsageCategory {
    @Schema(description = "A map with the grouping of stores", requiredMode = NOT_REQUIRED)
    @Size(min = 1)
    private Map<UsageCategory, List<StoreUsageCategoryUpdate>> stores;
}
