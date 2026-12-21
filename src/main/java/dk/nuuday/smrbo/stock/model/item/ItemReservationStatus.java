package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.stock.model.reservation.ReservationType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Schema(description = "Reservation status for an item")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ItemReservationStatus implements Serializable {
    @Schema(description = "The reservation type", example = "SOFT", requiredMode = REQUIRED)
    private ReservationType reservationType;
    @Schema(description = "Item number to reserve", example = "600631", requiredMode = REQUIRED)
    private String itemNumber;
    @Schema(description = "Set to the warehouse id if reserving for home shipment", example = "1")
    private Integer warehouseId;
    @Schema(description = "Set to the store id if reserving for pickup in a store")
    private Integer storeId;
    @Schema(description = "Reference in the calling system, e.g an order id", example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86", requiredMode = REQUIRED)
    private String reference;
    @Schema(description = "Expire time if this is a soft reservation")
    private LocalDateTime expireTime;
}
