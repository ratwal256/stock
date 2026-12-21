package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.model.StatusType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.util.EnumMap;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StoreItemsInStockResponse {

    @Schema(description = "Internal tracking id that can be used to identify the request in Grafana")
    private String trackingId;

    @NonNull
    @Schema(description = "If result is INPUT_ERROR or INTERNAL_ERROR the message property will contain details about the error.", requiredMode = REQUIRED)
    private Result result;

    @NonNull
    @Schema(description = "A more detailed error message if result is not SUCCESS", requiredMode = REQUIRED)
    private String message;

    @Schema(description = "Map with details about the items in stock, Status type is key", requiredMode = REQUIRED)
    private EnumMap<StatusType, List<StoreItem>> storeItems;
}
