package dk.nuuday.smrbo.stock.model.item;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Schema(description = "Reservation request for an item")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ItemReservation implements Serializable {
    @Schema(description = "Item number to reserve", example = "600631", requiredMode = REQUIRED)
    @NotEmpty
    private String itemNumber;
    @Schema(description = "Set to the warehouse id if reserving for home shipment", example = "1")
    private Integer warehouseId;
    @Schema(description = "Set to the store id if reserving for pickup in a store")
    private Integer storeId;
    @Schema(description = "Reference in the calling system, e.g an order id", example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86", requiredMode = REQUIRED)
    @Size(max = 36, message = "Can be up to 36 characters")
    @NotEmpty
    private String reference;
    @Schema(description = "Serial details to perform validation against itemNumber", requiredMode = NOT_REQUIRED)
    private @Valid List<SerialDetail> serialDetail;
    @Schema(description = "Flag indicating reservation of outlet items", example = "Y", requiredMode = NOT_REQUIRED)
    private String outletSale;

    @AssertTrue(message = "storeId and warehouseId cannot be in same request, but one is required")
    @Valid
    @JsonIgnore
    public boolean isValidRequest() {
        return (storeId == null) != (warehouseId == null);
    }
}
