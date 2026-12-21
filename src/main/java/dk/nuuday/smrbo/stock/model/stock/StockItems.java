package dk.nuuday.smrbo.stock.model.stock;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockItems implements Serializable {
    @Schema(description = "List of item numbers to get availability for", requiredMode = REQUIRED, example = "[ 600677 ]")
    @NotEmpty
    private List<@Size(min = 1, max = 10) String> itemNumber;
    @Schema(description = "Optional store id", example = "7858")
    private Integer storeId;
    @Schema(description = "Optional warehouse id, 1 for central warehouse", example = "1")
    private Integer warehouseId;
}
