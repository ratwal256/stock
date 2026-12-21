package dk.nuuday.smrbo.stock.model.stock;

import dk.nuuday.smrbo.stock.model.StatusType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
@NoArgsConstructor
public class StockItemResponse {

    private Long id;

    private String itemNumber;

    private Integer storeId;

    private LocationType location;

    private StatusType status;

    private LocalDateTime added;

    private LocalDateTime removed;

    private BigDecimal costPrice;

    private BigDecimal currentValue;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private BigDecimal financialCurrentValue;

    private String shipmentReference;
}
