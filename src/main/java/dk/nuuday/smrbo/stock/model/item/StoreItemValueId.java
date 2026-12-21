package dk.nuuday.smrbo.stock.model.item;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StoreItemValueId implements Serializable {
    private String itemNumber;
    private Integer storeId;
}
