package dk.nuuday.smrbo.stock.model.reservations;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ListReservationsResponse implements Serializable {

    @Schema(description = "Internal tracking id that can be used to identify the request in Grafana")
    private String trackingId;

    @Schema(description = "If result is INPUT_ERROR or INTERNAL_ERROR the message property will contain details about the error.", requiredMode = REQUIRED)
    private Result result;

    @Schema(description = "A more detailed error message if result is not SUCCESS", requiredMode = REQUIRED)
    private String message;

    @Schema(description = "List of store pickup orders", requiredMode = REQUIRED)
    private List<StorePickupOrder> storePickupOrders;

    @Schema(description = "Current page number", requiredMode = REQUIRED)
    private long pageNumber;

    @Schema(description = "Current page size", requiredMode = REQUIRED)
    private long pageSize;

    @Schema(description = "The total number of pages for this result", requiredMode = REQUIRED)
    private long totalNumberOfPages;

    @Schema(description = "Total number of items for this result", requiredMode = REQUIRED)
    private long totalNumberOfItems;
}
