package dk.nuuday.smrbo.stock.model.inventory;

import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@NoArgsConstructor(force = true)
@AllArgsConstructor
@Builder
public class InventoryStatusItemDetails implements Serializable {
    @Schema(description = "The id of the inventory status item", requiredMode = REQUIRED)
    private Long id;
    @Schema(description = "The item number", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "Description of the item", requiredMode = REQUIRED)
    private String description;
    @Schema(description = "The EAN number of the item", requiredMode = REQUIRED)
    private String ean;
    @Schema(description = "The category of the item", requiredMode = REQUIRED)
    private InventoryItemCategory category;
    @Schema(description = "The expected quantity of this item", requiredMode = REQUIRED)
    private Integer quantity;
    @Schema(description = "The counted quantity of this item", requiredMode = REQUIRED)
    private Integer countedQuantity;
    @Schema(description = "Adjusted quantity for this item", requiredMode = REQUIRED)
    private Integer adjustedQuantity;
    @Schema(description = "The status of the adjustment", requiredMode = REQUIRED)
    private StatusType adjustmentStatus;
    @Schema(description = "Difference in cost for this item after adjustments", example = "233.25", requiredMode = REQUIRED)
    private BigDecimal costDifference;
    @Schema(description = "The serial type of this item", requiredMode = REQUIRED)
    private ItemDetailType serialType;
    @Schema(description = "The serial value of this item")
    private String serialValue;
    @Schema(description = "When this count was last updated", requiredMode = REQUIRED)
    private String updatedBy;
    @Schema(description = "The user who updated this count last", requiredMode = REQUIRED)
    private LocalDateTime updatedAt;
    @Schema(description = "Location of the item if serialized")
    private LocationType location;
    @Schema(description = "The status of the item if serialized")
    private StatusType status;

    // Constructor used by InventoryStatusItemRepository
    public InventoryStatusItemDetails(Long id, String itemNumber, String description, String ean,
                                      InventoryItemCategory category, Integer quantity,
                                      Integer countedQuantity, ItemDetailType serialType,
                                      String serialValue, String updatedBy, LocalDateTime updatedAt,
                                      Integer adjustedQuantity, BigDecimal costDifference, StatusType adjustmentStatus) {
        this.id = id;
        this.itemNumber = itemNumber;
        this.description = description;
        this.ean = ean;
        this.category = category;
        this.quantity = quantity;
        this.countedQuantity = countedQuantity;
        this.serialType = serialType;
        this.serialValue = serialValue;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
        this.adjustedQuantity = adjustedQuantity;
        this.costDifference = costDifference;
        this.adjustmentStatus = adjustmentStatus;
    }
}
