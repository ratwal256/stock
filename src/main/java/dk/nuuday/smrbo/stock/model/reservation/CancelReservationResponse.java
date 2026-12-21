package dk.nuuday.smrbo.stock.model.reservation;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.model.item.ItemReference;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor(force = true)
@AllArgsConstructor
public class CancelReservationResponse implements Serializable {
    @Schema(description = "Internal tracking id that can be used to identify the request in Grafana", requiredMode = REQUIRED)
    private String trackingId;

    @NonNull
    @Schema(description = "If result is INPUT_ERROR or INTERNAL_ERROR the message property will contain details about the error.", requiredMode = REQUIRED)
    private Result result;

    @NonNull
    @Schema(description = "A more detailed error message if result is not SUCCESS", requiredMode = REQUIRED)
    private String message;

    @NonNull
    @Schema(description = "rootReference of the reservation that was cancelled", requiredMode = REQUIRED)
    private String rootReference;

    @Schema(description = "The items that was cancelled", requiredMode = REQUIRED)
    @Builder.Default
    private List<ItemReference> items = new ArrayList<>();
}
