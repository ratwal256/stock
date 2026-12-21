package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.model.shipping.SerialDetails;
import dk.nuuday.smrbo.model.shipping.StoreShipment;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class StoreItemEnRoute {

    private LocalDate expectedDeliveryDate;
    private String itemNumber;
    private Integer totalExpectedItems;
    private Long shipmentId;
    private String trackingNumber;
    private Integer storeId;
    private StoreShipment.StatusEnum status;
    private List<SerialDetails> items;
}
