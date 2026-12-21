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
public class ItemHardReservation implements Serializable {
    @Schema(description = "Reference in the calling system, e.g an order id", example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86", requiredMode = REQUIRED)
    @Size(max = 36, message = "Can be up to 36 characters")
    @NotEmpty
    private String reference;
}
