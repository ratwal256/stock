package dk.nuuday.smrbo.stock.model.replenisment;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AutomaticReplenishmentStoreId implements Serializable {
    private String automaticReplenishment;
    private Integer storeId;
}
