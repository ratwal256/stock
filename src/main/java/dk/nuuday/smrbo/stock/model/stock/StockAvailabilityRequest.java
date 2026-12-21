package dk.nuuday.smrbo.stock.model.stock;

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
public class StockAvailabilityRequest implements Serializable {
    @Schema(description = "Item number for stock item", example = "600631", requiredMode = REQUIRED)
    private String itemNumber;
}
