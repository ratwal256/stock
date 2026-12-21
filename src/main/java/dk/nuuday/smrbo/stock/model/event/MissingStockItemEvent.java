package dk.nuuday.smrbo.stock.model.event;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MissingStockItemEvent {
    private String transactionIdentification;
    private Long stockItemId;
    private String itemNumber;
    private String itemDetailKey;
    private String itemDetailValue;
    private LocalDateTime eventTime;
    private String eventInitiator;
    private Long storeId;
    private BigDecimal financialImpact;
    private String event;
    private String eventDetailKey1;
    private String eventDetailValue1;
    private String eventDetailKey2;
    private String eventDetailValue2;
    private LocalDateTime exportedTime;
    private String status;
}
