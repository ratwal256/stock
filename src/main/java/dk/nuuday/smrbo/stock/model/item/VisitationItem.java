package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.stock.model.stock.LocationType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VisitationItem implements Serializable {
    @Schema(description = "The item details", example = "iPhone 7 Sort 256GB-SDH", requiredMode = REQUIRED)
    private ItemDetails itemDetails;
    @Schema(description = "The store id for this item", example = "7858", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "The store name for this item", example = "Hillerød", requiredMode = REQUIRED)
    private String storeName;
    @Schema(description = "The item number for this item", example = "600631", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "The current location for this item", example = "IN_STORE", requiredMode = NOT_REQUIRED)
    private LocationType location;
    @Schema(description = "Reason for this item", example = "Mismatched item", requiredMode = NOT_REQUIRED)
    private String reason;
    @Schema(description = "The ticket id for this item", example = "OER-20231013-02908", requiredMode = NOT_REQUIRED)
    private String ticketId;
    @Schema(description = "The date the item was returned", example = "2021-01-01T00:00:00", requiredMode = REQUIRED)
    private LocalDateTime returnDate;
    @Builder.Default
    @Schema(description = "List of serial numbers for this item", requiredMode = NOT_REQUIRED)
    private List<SerialDetail> items = new ArrayList<>();
}
