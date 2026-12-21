package dk.nuuday.smrbo.stock.model.inventory;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@NoArgsConstructor(force = true)
@AllArgsConstructor
@Builder
public class InventoryStatusSummary implements Serializable {
    @Schema(description = "The id of the inventory status", requiredMode = REQUIRED)
    private Long id;
    @Schema(description = "The id of the store", example = "7878", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "Name of the store", example = "YouSee Lyngby", requiredMode = REQUIRED)
    private String storeName;
    @Schema(description = "The date the inventory status was created", example = "2020-01-01", requiredMode = REQUIRED)
    private LocalDate createdAt;
    @Schema(description = "The user that created the inventory status", example = "johndoe@nuuday.dk", requiredMode = REQUIRED)
    private String createdBy;
    @Schema(description = "Status of the inventory status", example = "IN_PROGRESS", requiredMode = REQUIRED)
    private Status status;
    @Schema(description = "Type of the inventory status", example = "FULL", requiredMode = REQUIRED)
    private InventoryStatusType statusType;
    @Schema(description = "List of users connected via a scanner", requiredMode = REQUIRED)
    @Builder.Default
    private List<String> scannerUsers = new ArrayList<>();
    @Schema(description = "Notes about the status after it has been finished")
    private String notes;
    @Schema(description = "Difference in cost for this item inventory", example = "233.25", requiredMode = REQUIRED)
    private BigDecimal costDifference;
    @Builder.Default
    @Schema(description = "The status of the inventory count for each category", requiredMode = REQUIRED)
    private Map<InventoryItemCategory, InventoryCountStatus> countStatus = new EnumMap<>(InventoryItemCategory.class);
    @Schema(description = "Details about the item groups configured on partial status", requiredMode = NOT_REQUIRED)
    private List<ItemGroupSummary> itemGroups;
    @Schema(description = "Details about the item numbers", requiredMode = NOT_REQUIRED)
    private List<ItemNumberSummary> itemNumbers;

    @Schema(description = "The total number of items that were counted", example = "100", requiredMode = REQUIRED)
    public Integer getTotalCountedItems() {
        return countStatus.values().stream().mapToInt(InventoryCountStatus::getCountedQuantity).sum();
    }

    @Schema(description = "The total number of items that were counted", example = "100", requiredMode = REQUIRED)
    public Integer getTotalExpectedItems() {
        return countStatus.values().stream().mapToInt(InventoryCountStatus::getExpectedQuantity).sum();
    }

    @Schema(description = "The total number of items that are still missing", example = "100", requiredMode = REQUIRED)
    public Integer getTotalMissingItems() {
        return countStatus.values().stream().mapToInt(InventoryCountStatus::getMissingQuantity).sum();
    }

    @Schema(description = "The total number of adjusted items", example = "100", requiredMode = REQUIRED)
    public Integer getTotalAdjustedItems() {
        return countStatus.values().stream().mapToInt(InventoryCountStatus::getAdjustedQuantity).sum();
    }

    @Schema(description = "The total number of unexpected items", example = "100", requiredMode = REQUIRED)
    private Integer totalUnexpectedItems;
}
