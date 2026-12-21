package dk.nuuday.smrbo.stock.model.stock;

import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;


import java.math.BigDecimal;

public interface StockOverviewRow {
    Long getId();
    String getItemNumber();
    Integer getStoreId();
    LocationType getLocation();
    StatusType getStatus();
    BigDecimal getCurrentValue();
    String getDescription();
    String getItemGroup();
    String getItemGroupDescription();
    AssortmentStatus getAssortmentStatus();
    String getEanValue();
}
