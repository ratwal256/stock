package dk.nuuday.smrbo.stock.model.item;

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
    @Schema(description = "Item number for stock item (SKU).", example = "600631", requiredMode = NOT_REQUIRED)
    @Size(max = 10, message = "Can be up to 10 characters")
    @NotEmpty
    private String itemNumber;
    @Schema(description = "List of serial details for the item", requiredMode = NOT_REQUIRED)
    private List<SerialDetail> serialDetail;
}
