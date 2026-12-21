package dk.nuuday.smrbo.stock.model;

import java.time.LocalDate;

public interface IrisReportStockLevels {
    LocalDate getReportDate();
    String getItemNumber();
    Integer getAmountInStock();
    Integer getStoreId();
}
