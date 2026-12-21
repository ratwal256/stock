package dk.nuuday.smrbo.stock.model.item;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Schema(description = "Request to make confirmation of pickup of items, this request will remove the item from Stock.")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RemoveItemsRequest implements Serializable {
    @Schema(description = "Optional store id.", example = "7878", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "Reference number of the request at Order level.", example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86", requiredMode = REQUIRED)
    private String rootReference;
    @Schema(description = "quoteNumber", example = "123345566", requiredMode = NOT_REQUIRED)
    private String quoteNumber;
    @Schema(description = "Tracking identifier for Shipment.", example = "c1d33444-5971-4452-80c1-0a3b4247cd86")
    private String shipmentTrackingId;
    @Schema(description = "List of items that need be removed from stock.", requiredMode = REQUIRED)
    private List<RemoveItem> items;
}
