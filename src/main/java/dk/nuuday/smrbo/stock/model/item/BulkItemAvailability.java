package dk.nuuday.smrbo.stock.model.item;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkItemAvailability implements Serializable {
    @Schema(description = "Item number")
    private String itemNumber;

    @Schema(description = "EAN")
    private String eanValue;

    @Schema(description = "List of Stock availabilies in warehouses")
    private List<ItemAvailability> warehouses;

    @Schema(description = "List of Stock availabilies in stores")
    private List<ItemAvailability> stores;
}
