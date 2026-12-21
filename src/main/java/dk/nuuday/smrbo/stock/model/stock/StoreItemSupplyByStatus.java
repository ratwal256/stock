package dk.nuuday.smrbo.stock.model.stock;

import dk.nuuday.smrbo.stock.model.StatusType;

public interface StoreItemSupplyByStatus {
    StatusType getStatus();
    Integer getSupplyCount();
}
