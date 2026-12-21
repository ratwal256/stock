package dk.nuuday.smrbo.stock.model.reservations;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor(force = true)
@AllArgsConstructor
public class PrepareReservationResponse implements Serializable {
    @Schema(description = "Internal tracking id that can be used to identify the request in Grafana", requiredMode = REQUIRED)
    private String trackingId;

    @NonNull
    @Schema(description = "If result is INPUT_ERROR or INTERNAL_ERROR the message property will contain details about the error.", requiredMode = REQUIRED)
    private PrepareReservationResult result;

    @NonNull
    @Schema(description = "A more detailed error message if result is not SUCCESS", requiredMode = REQUIRED)
    private String message;

    @NonNull
    @Schema(description = "Updated details about the pickup order", requiredMode = REQUIRED)
    private StorePickupOrder storePickupOrder;
}
