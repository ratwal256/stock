package dk.nuuday.smrbo.stock.model.inventory;

import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@NoArgsConstructor(force = true)
public class ItemNumberSummary implements Serializable {
    @Schema(description = "The item number", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "The item description", requiredMode = REQUIRED)
    private String description;
    @Schema(description = "The items EAN number", requiredMode = REQUIRED)
    private String ean;
    @Schema(description = "Description of the item group", requiredMode = REQUIRED)
    private String itemGroupDescription;
    @Schema(description = "The items assortment status", requiredMode = REQUIRED)
    private AssortmentStatus assortmentStatus;
    @Schema(description = "The number of items of this item number", requiredMode = REQUIRED)
    private long count;

    // Constructor used by InventoryStatusRepository.getItemNumberCount query
    public ItemNumberSummary(String itemNumber, String description, String ean, String itemGroupDescription, AssortmentStatus assortmentStatus, long count) {
        this.itemNumber = itemNumber;
        this.description = description;
        this.ean = ean;
        this.itemGroupDescription = itemGroupDescription;
        this.assortmentStatus = assortmentStatus;
        this.count = count;
    }
}
