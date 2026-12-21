package dk.nuuday.smrbo.stock.model;

import java.time.LocalDate;

public interface IrisReportStockMovements {
    LocalDate getSalesDate();
    String getItemNumber();
    Integer getAmountSold();
    Integer getStoreId();
}
