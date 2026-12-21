package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StoreItem implements Serializable {
    @Schema(description = "The id for this stock item", example = "1", requiredMode = REQUIRED)
    private Long stockItemId;
    @Schema(description = "The store id for this item", example = "7858", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "The item number for this item", example = "600631", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "The current location for this item", example = "IN_STORE", requiredMode = REQUIRED)
    private LocationType location;
    @Schema(description = "The current status for this item", example = "SELLABLE", requiredMode = REQUIRED)
    private StatusType status;
    @Builder.Default
    @Schema(description = "List of serial numbers for this item", requiredMode = REQUIRED)
    private List<SerialDetail> items = new ArrayList<>();
}
