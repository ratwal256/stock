package dk.nuuday.smrbo.stock.model.inventory;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@NoArgsConstructor(force = true)
@AllArgsConstructor
@Builder
public class InventoryStatusListItem implements Serializable {
    @Schema(description = "The id of the inventory status", requiredMode = REQUIRED)
    private Long id;
    @Schema(description = "The id of the store", example = "7878", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "Status of the inventory status", example = "COMPLETED", requiredMode = REQUIRED)
    private Status status;
    @Schema(description = "Type of the inventory status", example = "FULL", requiredMode = REQUIRED)
    private InventoryStatusType statusType;
    @Schema(description = "The date the inventory status was created", example = "2020-01-01", requiredMode = REQUIRED)
    private LocalDate createdAt;
    @Schema(description = "The user that created the inventory status", example = "John Doe", requiredMode = REQUIRED)
    private String createdBy;
    @Schema(description = "Number of items counted in this status", example = "2543", requiredMode = REQUIRED)
    private Integer countedItems;
    @Schema(description = "Difference in cost for this item inventory", example = "233.25", requiredMode = REQUIRED)
    private BigDecimal costDifference;
}
