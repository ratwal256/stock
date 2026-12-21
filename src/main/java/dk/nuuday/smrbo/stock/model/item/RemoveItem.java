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
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Information about item for which we need to be remove from stock.")
public class RemoveItem implements Serializable {
    @Schema(description = "Item number for stock item (SKU).", example = "600631", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "Reference number of the request at Item level.", example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86", requiredMode = REQUIRED)
    private String reference;
    @Schema(description = "This refers to the status of the package that is collected by the customer.", example = "COLLECTED_IN_STORE", requiredMode = REQUIRED)
    private ShipmentItemStatus shipmentStatus;
    private List<SerialDetail> serialDetail;
    @Schema(description = "Flag indicating reservation of outlet items", example = "Y", requiredMode = NOT_REQUIRED)
    private String outletSale;
}
