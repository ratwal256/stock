package dk.nuuday.smrbo.stock.model.replenisment;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MinimumStockLevel implements Serializable {
    @Schema(description = "The item number", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "The store id", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "The minimum stock level configured", requiredMode = REQUIRED)
    private Integer minimum;
}
