package dk.nuuday.smrbo.stock.model.inventory;

import java.math.BigDecimal;

public interface InventoryCategoryStatusCount {
    InventoryItemCategory getInventoryItemCategory();
    Integer getExpectedQuantity();
    Integer getCountedQuantity();
    Integer getMissingQuantity();
    Integer getAdjustedQuantity();
    BigDecimal getCostDifference();
}
