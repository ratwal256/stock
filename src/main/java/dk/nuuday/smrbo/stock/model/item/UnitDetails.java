package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UnitDetails {
    @Schema(description = "The internal id of the item", requiredMode = REQUIRED, example = "1")
    private Long stockItemId;
    @Schema(description = "The itemNumber", requiredMode = REQUIRED, example = "600631")
    private String itemNumber;
    private String itemGroup;
    private String itemGroupDescription;
    private String description;
    @Schema(description = "The items EAN number (barcode)", requiredMode = REQUIRED)
    private String ean;
    @Schema(description = "The items secondary EAN number (barcode)", requiredMode = NOT_REQUIRED)
    private String ean2;
    @Schema(description = "The current location of the unit", example = "IN_STORE", requiredMode = REQUIRED)
    private LocationType location;
    @Schema(description = "The current store where the unit is located", example = "7878", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "The current store where the unit is located", example = "YouSee Fisketorvet", requiredMode = REQUIRED)
    private String storeName;
    @Schema(description = "The assortment code for the item", example = "UNDER_INTRO", requiredMode = REQUIRED)
    private AssortmentStatus assortmentStatus;
    @Schema(description = "Current status of the unit", example = "SELLABLE", requiredMode = REQUIRED)
    private StatusType statusType;
    @Schema(description = "IMEI or serial number of the unit", requiredMode = REQUIRED)
    private SerialDetail serialDetail;
    @Schema(description = "A list of events for this item", requiredMode = REQUIRED)
    private List<StockItemEvent> stockItemEvents;
    @Schema(description = "Timestamp when the unit was added to stock", example = "2024-02-03 23:23:10", requiredMode = REQUIRED)
    private LocalDateTime added;
    @Schema(description = "Timestamp when the unit was removed from", example = "2024-02-03 23:23:10", requiredMode = NOT_REQUIRED)
    private LocalDateTime removed;
}
