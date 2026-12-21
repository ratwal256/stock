
package dk.nuuday.smrbo.stock.model.stock;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BulkStockAvailabilityRequest implements Serializable {
    @Schema(description = "Stock item details to request", requiredMode = REQUIRED)
    private @Valid StockItems stockItems;
}
