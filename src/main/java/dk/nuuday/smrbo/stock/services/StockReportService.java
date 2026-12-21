package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.model.store.StoreDetails;
import dk.nuuday.smrbo.stock.model.stock.StockOverviewRow;
import dk.nuuday.smrbo.stock.repositories.StockReportRepository;
import dk.nuuday.smrbo.stock.services.facade.StoreFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Slf4j
public class StockReportService {

    private final StockReportRepository stockReportRepository;
    private final StockReportGenerator stockReportGenerator;
    private final EmailService emailService;
    private final StoreFacadeService storeFacadeService;

    @Async
    @Transactional(readOnly = true)
    public void generateAndSendReportAsync(String reportType, List<String> emails) {
        long startTime = System.currentTimeMillis();
        try {
            File csvFile = generateCsvFile(reportType);
            emailService.sendEmailWithAttachment(
                emails,
                "Stock Overview Report",
                "Please find attached the Stock Overview Report.",
                csvFile
            );

            long totalTime = System.currentTimeMillis() - startTime;
            log.info("Stock report generated and sent to {} in {} ms", emails, totalTime);

        } catch (Exception e) {
            log.error("Error generating stock overview report", e);
        }
    }

    @Transactional(readOnly = true)
    protected File generateCsvFile(String reportType) throws Exception {

        if (!"STOCK_OVERVIEW".equalsIgnoreCase(reportType)) {
            throw new IllegalArgumentException("Unsupported report type: " + reportType);
        }
        List<StoreDetails> stores = storeFacadeService.getStores();

        Map<Integer, String> storeNames = stores.stream()
            .collect(Collectors.toMap(
                StoreDetails::getAoId,
                StoreDetails::getName
            ));

        File csvFile;

        try (Stream<StockOverviewRow> rowsStream = stockReportRepository.streamStockOverviewRows()) {
            AtomicLong rowCount = new AtomicLong();
            Stream<StockOverviewRow> countingStream = rowsStream.peek(r -> rowCount.incrementAndGet());
            csvFile = stockReportGenerator.generateStockCsv(countingStream, storeNames);
        }

        return csvFile;
    }
}

