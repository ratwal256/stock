package dk.nuuday.smrbo.stock.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class IrisReportData {
    private List<IrisReportStockMovements> stockMovements;
    private List<IrisReportStockLevels> stockLevels;
    private List<IrisReportImeiNumbers> imeiNumber;
}
