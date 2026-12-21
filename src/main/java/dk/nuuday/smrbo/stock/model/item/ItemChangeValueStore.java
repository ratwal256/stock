package dk.nuuday.smrbo.stock.model.item;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor(force = true)
@AllArgsConstructor
public class ItemChangeValueStore implements Serializable {
    private Integer storeId;
    private String storeName;
    private BigDecimal currentValue;
    private Integer currentStock;
}
