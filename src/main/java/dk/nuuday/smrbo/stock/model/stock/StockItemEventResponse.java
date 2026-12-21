package dk.nuuday.smrbo.stock.model.stock;

import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
@NoArgsConstructor
public class StockItemEventResponse {

    private Long id;

    private Long stockItemId;

    private Integer storeId;

    private ItemEventType event;

    private ItemEventKeyType key;

    private String value;

    private ItemEventKeyType secondaryKey;

    private String secondaryValue;

    private ItemEventKeyType tertiaryKey;

    private String tertiaryValue;

    private StatusType fromStatus;

    private StatusType toStatus;

    private String createdBy;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
