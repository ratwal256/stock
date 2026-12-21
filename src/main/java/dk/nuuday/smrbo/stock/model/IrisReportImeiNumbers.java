package dk.nuuday.smrbo.stock.model;

import java.time.LocalDate;
public interface IrisReportImeiNumbers {

    LocalDate getSalesDate();
    String getItemNumber();
    String getImeiNumber();
    Integer getStoreId();

}
