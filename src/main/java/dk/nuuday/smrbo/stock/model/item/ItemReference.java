package dk.nuuday.smrbo.stock.model.item;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Schema(description = "Reservation request for an item")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ItemReference implements Serializable {
    @Schema(description = "The IRIS item number", example = "600631", requiredMode = REQUIRED)
    @NotEmpty
    private String itemNumber;
    @Schema(description = "Reference in the calling system, e.g an order id", example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86", requiredMode = REQUIRED)
    @Size(max = 36)
    @NotEmpty
    private String reference;
}
