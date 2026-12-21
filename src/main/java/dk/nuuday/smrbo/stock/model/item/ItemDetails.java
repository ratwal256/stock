package dk.nuuday.smrbo.stock.model.item;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ItemDetails implements Serializable {
    @Schema(description = "The itemNumber", requiredMode = REQUIRED, example = "600631")
    private String itemNumber;
    @Schema(description = "Short description/name of the item", requiredMode = REQUIRED, example = "iPhone 11, 128gb, blue")
    private String description;
    @Schema(description = "The manufacturer name", requiredMode = REQUIRED, example = "Apple")
    private String manufacturer;
    private String productType;
    private String imageUrl;
    private String itemGroup;
    private String itemGroupDescription;
    @Builder.Default
    private AssortmentStatus assortmentStatus = AssortmentStatus.UNDER_INTRO;
    @Builder.Default
    @Schema(description = "Serial type for the item", requiredMode = REQUIRED, example = "NONE")
    private ItemDetailType itemSerialType = ItemDetailType.NONE;
    @Schema(description = "The items EAN number (barcode)", requiredMode = REQUIRED)
    private String ean;
    @Schema(description = "The items secondary EAN number (barcode) if any", requiredMode = NOT_REQUIRED)
    private String ean2;
    private List<String> eanOverrides;
    private LocalDateTime estimatedDeliveryDate;
    @Schema(description = "If the item is set to automatic replenishment", requiredMode = REQUIRED, example = "true")
    private Boolean automaticReplenishment;
    @Schema(description = "If the item is set to manual replenishment allowed", requiredMode = REQUIRED, example = "false")
    private Boolean manualReplenishmentAllowed;
    @Schema(description = "The cost price of the item from IRIS", requiredMode = REQUIRED, example = "100.00")
    private BigDecimal costPrice;
    private String replacesItemNumber;
    private String replacedByItemNumber;
    @Schema(description = "The current average value of the item", requiredMode = REQUIRED, example = "100.00")
    private BigDecimal currentValue;
    private ItemReturnToType itemReturnTo;
    private Boolean backOrderAlwaysAllow;
    private Boolean backOrderAllow;
    private Integer backOrderMaxCount;
    private Integer backOrderReserveCount;
    private LocalDate backOrderFromDate;
    private LocalDate backOrderToDate;
    private LocalDate availabilityDate;
    private String comment;
    private String preBackOrderDeliveryOption;
}
