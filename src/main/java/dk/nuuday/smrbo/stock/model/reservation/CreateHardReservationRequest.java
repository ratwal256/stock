package dk.nuuday.smrbo.stock.model.reservation;

import dk.nuuday.smrbo.stock.model.item.ItemHardReservation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Schema(description = "Request to create hard reservation")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateHardReservationRequest implements Serializable {
    @Schema(description = "Reference in the calling system, e.g an order id", example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86", requiredMode = REQUIRED)
    @Size(max = 36, message = "Can be up to 36 characters")
    @NotEmpty
    private String rootReference;
    @Schema(description = "List of reservations to change to hard", requiredMode = REQUIRED)
    @Builder.Default
    @NotEmpty
    private @Valid List<ItemHardReservation> items = new ArrayList<>();
}
