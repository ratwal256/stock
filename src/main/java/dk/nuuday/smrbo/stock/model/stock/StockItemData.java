package dk.nuuday.smrbo.stock.model.stock;

import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "All details about a stock item")
public class StockItemData {
    @Schema(description = "The ID of the stock item", requiredMode = REQUIRED)
    private Long stockItemId;
    @Schema(description = "The item number", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "The store where the item is located", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "The status of the item", requiredMode = REQUIRED)
    private StatusType status;
    @Schema(description = "The location of the item", requiredMode = REQUIRED)
    private LocationType location;
    @Schema(description = "Time when the item was added", requiredMode = REQUIRED)
    private LocalDateTime added;
    @Schema(description = "Time when the item was removed", requiredMode = NOT_REQUIRED)
    private LocalDateTime removed;
    @Schema(description = "Purchase price when the item was added", requiredMode = REQUIRED)
    private BigDecimal costPrice;
    @Schema(description = "The current value of the item", requiredMode = REQUIRED)
    private BigDecimal currentValue;
    @Schema(description = "The item detail assortment status", requiredMode = REQUIRED)
    private AssortmentStatus assortmentStatus;
    @Schema(description = "The last event type", requiredMode = REQUIRED)
    private ItemEventType eventType;
    @Schema(description = "The last event value", requiredMode = REQUIRED)
    private String eventValue;
    @Schema(description = "The items detail type", requiredMode = NOT_REQUIRED)
    private ItemDetailType detailType;
    @Schema(description = "The items detail value", requiredMode = NOT_REQUIRED)
    private String detailValue;
    @Schema(description = "The items description", requiredMode = NOT_REQUIRED)
    private String description;
    @Schema(description = "The items group", requiredMode = NOT_REQUIRED)
    private String itemGroup;
}

