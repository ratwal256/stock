package dk.nuuday.smrbo.stock.model.item;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.Length;

import java.io.Serializable;
import java.time.LocalDate;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ItemDetailsUpdateRequest implements Serializable {
    @Schema(description = "Automatic replenishment.", example = "false")
    private Boolean automaticReplenishment;
    @Schema(description = "Manual replenishment.", example = "true")
    private Boolean manualReplenishmentAllowed;
    @Schema(description = "Replaces itemNumber.", example = "78712")
    private String replacesItemNumber;
    @Schema(description = "Replace by itemNumber.", example = "78713")
    private String replacedByItemNumber;
    @Schema(description = "Replace by itemNumber.", example = "Logistikcenteret")
    private ItemReturnToType itemReturnTo;
    @Schema(description = "Back order always allow.", example = "false")
    private Boolean backOrderAlwaysAllow;
    @Schema(description = "Back order.", example = "false")
    private Boolean backOrderAllow;
    @Schema(description = "Back order max count.", example = "0")
    private Integer backOrderMaxCount;
    @Schema(description = "Back order from date.")
    private LocalDate backOrderFromDate;
    @Schema(description = "Back order to date.")
    private LocalDate backOrderToDate;
    @Schema(description = "Assortment status.", example = "UNDER_INTRO")
    private AssortmentStatus assortmentStatus;
    @Schema(description = "The items serial type", example = "NONE")
    private ItemDetailType itemSerialType;
    @Length(max = 255)
    @Schema(description = "A comment for the item", example = "Item has 3 years warranty.")
    private String comment;
    @Length(max = 255)
    @Schema(description = "Delivery option for pre-backorder items.", example = "Option1" )
    private String preBackOrderDeliveryOption;
}
