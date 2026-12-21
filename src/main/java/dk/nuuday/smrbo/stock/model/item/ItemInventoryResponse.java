package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ItemInventoryResponse {

    @Schema(description = "Internal tracking id that can be used to identify the request in Grafana")
    private String trackingId;

    @Schema(description = "If result is INPUT_ERROR or INTERNAL_ERROR the message property will contain details about the error.", requiredMode = REQUIRED)
    private Result result;

    @Schema(description = "A more detailed error message if result is not SUCCESS", requiredMode = REQUIRED)
    private String message;

    @Schema(description = "Item details List", requiredMode = REQUIRED)
    private List<Inventory> inventoryList;

    @Schema(description = "Pagination details", requiredMode = REQUIRED)
    private long pageNumber;
    @Schema(description = "Pagination details", requiredMode = REQUIRED)
    private long pageSize;
    @Schema(description = "Pagination details", requiredMode = REQUIRED)
    private long totalNumberOfPages;
    @Schema(description = "Pagination details", requiredMode = REQUIRED)
    private long totalNumberOfItems;
    @Schema(description = "Pagination details", requiredMode = REQUIRED)
    private boolean lastPage;
}
