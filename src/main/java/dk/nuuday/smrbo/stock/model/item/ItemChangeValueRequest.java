package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.events.accounting.CostCenterType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor(force = true)
@AllArgsConstructor
public class ItemChangeValueRequest implements Serializable {
    @NotNull
    @Schema(description = "The new value of the item", requiredMode = REQUIRED, example = "100.00")
    private BigDecimal newValue;
    @Schema(description = "List of stores to update", requiredMode = REQUIRED, example = "[7800,7947]")
    private List<Integer> stores;
    @Schema(description = "The cost center to update", requiredMode = REQUIRED, example = "HEADQUARTER")
    private CostCenterType costCenter;
}
