package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.stock.model.IrisReportData;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class IrisReportService {

    private final StockItemRepository stockItemRepository;

    public IrisReportData generateReportData() {
        log.info("Generating Iris report at {}", LocalDateTime.now());
        var toDate = LocalDateTime.now();
        var fromDate = toDate.minusDays(7);
        var inStockStatusTypes = List.of(StatusType.SELLABLE.name(), StatusType.RESERVED.name(), StatusType.DEMO.name(), StatusType.IMPERFECT.name(), StatusType.VISITATION.name());
        var soldRentedReplacedStatusTypes = List.of(StatusType.HANDED_TO_CUSTOMER.name());
        var imeiDetailTypes = List.of(ItemDetailType.IMEI.name(), ItemDetailType.IMEI2.name());

        var stockMovements = stockItemRepository.getIrisReportStockMovements(fromDate, toDate, soldRentedReplacedStatusTypes);
        var stockLevels = stockItemRepository.getIrisReportStockLevels(inStockStatusTypes);
        var imeiNumbers = stockItemRepository.getIrisReportImeiNumbers(fromDate, toDate, soldRentedReplacedStatusTypes, imeiDetailTypes);

        return IrisReportData.builder()
                .stockMovements(stockMovements)
                .stockLevels(stockLevels)
                .imeiNumber(imeiNumbers)
                .build();
    }
}
