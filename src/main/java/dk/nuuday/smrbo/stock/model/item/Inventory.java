package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.stock.model.StatusType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Inventory implements Serializable {
    @Schema(description = "The items details", requiredMode = REQUIRED)
    private ItemDetails itemDetails;
    @Schema(description = "The number of items in stock", requiredMode = REQUIRED, example = "10")
    private int inStock;
    @Schema(description = "Map with details about the items in stock, Status type is key", requiredMode = REQUIRED)
    private Map<Integer, Map<StatusType, List<StoreItem>>> storeItems;
}
