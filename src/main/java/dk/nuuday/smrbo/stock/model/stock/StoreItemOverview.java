package dk.nuuday.smrbo.stock.model.stock;

import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;

public interface StoreItemOverview {
    Long getStockItemId();
    Integer getStoreId();
    String getItemNumber();
    StatusType getStatus();
    LocationType getLocation();
    ItemDetailType getSerialType();
    String getSerialValue();
}
