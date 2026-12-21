package dk.nuuday.smrbo.stock.model.stock;

import java.math.BigDecimal;

public interface StoreItemUsage {
    Integer getStoreId();

    String getItemNumber();

    BigDecimal getUsage();
}
