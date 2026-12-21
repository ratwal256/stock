package dk.nuuday.smrbo.stock.model.inventory;

import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryItemDetails implements Serializable {
    @Schema(description = "The itemNumber", requiredMode = REQUIRED, example = "600631")
    private String itemNumber;
    @Schema(description = "Short description/name of the item", requiredMode = REQUIRED, example = "iPhone 11, 128gb, blue")
    private String description;
    @Schema(description = "The manufacturer name", requiredMode = REQUIRED, example = "Apple")
    private String manufacturer;
    @Schema(description = "The typoe of product", requiredMode = REQUIRED, example = "Terminals")
    private String productType;
    private String itemGroup;
    private String itemGroupDescription;
    @Builder.Default
    private AssortmentStatus assortmentStatus = AssortmentStatus.UNDER_INTRO;
    @Schema(description = "The items EAN number (barcode)", requiredMode = REQUIRED)
    private String ean;
    private BigDecimal costPrice;
    private String replacesItemNumber;
    private String replacedByItemNumber;
    @Schema(description = "Current status of the unit", example = "SELLABLE", requiredMode = REQUIRED)
    private StatusType status;
    @Schema(description = "The serial type of this item", requiredMode = REQUIRED)
    private ItemDetailType serialType;
    @Schema(description = "The serial value of this item")
    private String serialValue;
    @Schema(description = "The current store where the unit is located", example = "7878", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "The current location of the unit", example = "IN_STORE", requiredMode = REQUIRED)
    private LocationType location;
    @Schema(description = "The expected quantity of this item", requiredMode = REQUIRED)
    private Integer quantity;
    @Schema(description = "The counted quantity of this item", requiredMode = REQUIRED)
    private Integer countedQuantity;
}
