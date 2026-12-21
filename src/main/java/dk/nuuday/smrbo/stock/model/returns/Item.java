package dk.nuuday.smrbo.stock.model.returns;

import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Information about item.")
public class Item implements Serializable {
    @Schema(description = "Item number for stock item (SKU).", example = "600631",requiredMode = NOT_REQUIRED)
    @Size(max = 10, message = "Can be up to 10 characters")
    @NotEmpty
    private String itemNumber;
    @Schema(description = "Serial number for stock item.", requiredMode = NOT_REQUIRED)
    private List<SerialDetail> serialDetail;
    @Schema(description = "Reference of the order.", example = "1", requiredMode = NOT_REQUIRED)
    private String reference;
    @Schema(description = "Quote reference of the item.", example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86", requiredMode = NOT_REQUIRED)
    private String quoteItemReference;
    private ItemReturnEnums.ReturnReason returnReason;
    private ItemReturnEnums.ReturnStatus returnStatus;
}
