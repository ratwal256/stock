package dk.nuuday.smrbo.stock.model.item;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Information about stock availability")
public class ItemAvailability implements Serializable {
    @Schema(description = "Warehouse ID", example = "1")
    private Integer warehouseId;
    @Schema(description = "Store ID", example = "1234")
    private Integer storeId;
    @Schema(description = "Available quantity", example = "23", requiredMode = REQUIRED)
    private Integer availableQty;
    @Schema(description = "The estimated availability date if no items are available", example = "2024-05-20")
    private LocalDate availabilityDate;
    @Schema(description = "Presale or back order quantity")
    private Integer preBackOrderQty;
    @Schema(description = "Quantity of available outlet items", example = "1", requiredMode = NOT_REQUIRED)
    private Integer outletQty;
    @Schema(description = "Delivery option for pre-backorder items.", example = "Option4", requiredMode = NOT_REQUIRED )
    private String preBackOrderDeliveryOption;
}
