package dk.nuuday.smrbo.stock.model.item;

import io.swagger.v3.oas.annotations.media.Schema;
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
public class ItemChangeValueOverview implements Serializable {
    @Schema(description = "The items current cost price", requiredMode = REQUIRED, example = "1003.25")
    private BigDecimal costPrice;
    @Schema(description = "The item number", requiredMode = REQUIRED, example = "601603")
    private String itemNumber;
    @Schema(description = "The items description", requiredMode = REQUIRED, example = "Apple iPhone 27")
    private String description;
    @Schema(description = "The items assortment status", requiredMode = REQUIRED, example = "ASSORTMENT")
    private AssortmentStatus assortmentStatus;
    @Schema(description = "List of stores and their current data", requiredMode = REQUIRED)
    private List<ItemChangeValueStore> stores;
}
