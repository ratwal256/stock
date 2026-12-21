package dk.nuuday.smrbo.stock.controllers;

import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.stock.model.IrisReportData;
import dk.nuuday.smrbo.stock.model.stock.StockItemDetailResponse;
import dk.nuuday.smrbo.stock.services.AtlasReportService;
import dk.nuuday.smrbo.stock.services.AutomaticReplenishmentService;
import dk.nuuday.smrbo.stock.services.IrisReportService;
import dk.nuuday.smrbo.stock.services.ReservationService;
import dk.nuuday.smrbo.stock.services.facade.IrisServiceFacade;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

@RestController
@Slf4j
@Tag(name = "StockJobs")
@RequestMapping(path = {"/v1/jobs"})
@RequiredArgsConstructor
public class StockJobsController {
    private final ReservationService reservationService;
    private final IrisServiceFacade irisServiceFacade;
    private final IrisReportService irisReportService;
    private final AutomaticReplenishmentService automaticReplenishmentService;
    private final AtlasReportService atlasReportService;

    @PostMapping(path = "/delete-expired-soft-reservations", produces = "application/json")
    @Operation(summary = "Delete soft reservations that has expired", operationId = "deleteExpiredSoftReservations")
    public void deleteExpiredSoftReservations() {
        log.info(">>> deleteExpiredSoftReservations");
        reservationService.deleteExpiredSoftReservations();
        log.info("<<< deleteExpiredSoftReservations");
    }

    @PostMapping(path = "/import-from-iris-product-catalog", produces = "application/json")
    @Operation(summary = "Delete soft reservations that has expired", operationId = "importFromIrisProductCatalog")
    public void importFromIrisProductCatalog() {
        log.info(">>> importFromIrisProductCatalog");
        irisServiceFacade.importFromIrisProductCatalog();
        log.info("<<< importFromIrisProductCatalog");
    }

    @PostMapping(path = "/automatic-replenishment", produces = "application/json")
    @Operation(summary = "Execute automatic replenishment job", operationId = "executeAutomaticReplenishment")
    public void executeAutomaticReplenishment() throws InternalErrorException {
        log.info(">>> executeAutomaticReplenishment");
        automaticReplenishmentService.executeAutomaticReplenishment();
        log.info("<<< executeAutomaticReplenishment");
    }

    @PostMapping(path = "/generate-iris-report", produces = "application/json")
    @Operation(summary = "Generate Iris report", operationId = "generateIrisReport")
    public IrisReportData generateIrisReport() {
        log.info(">>> generateIrisReport");
        return irisReportService.generateReportData();
    }

    @PostMapping(path = "/upload-stock-item-details-report-to-Atlas")
    @Operation(summary = "Upload stock-item-details report to Atlas", operationId = "uploadStockItemDetailsReport")
    public ResponseEntity<String> generateStockItemDetailsReport() throws IOException {
        atlasReportService.uploadStockItemDetailsFileToAtlas();
        return ResponseEntity.ok("stock_item_details file uploaded to Atlas");
    }

    @PostMapping(path = "/upload-stock-items-report-to-Atlas")
    @Operation(summary = "upload stock-items report to Atlas", operationId = "uploadStockItemsReport")
    public ResponseEntity<String> generateStockItemsReport() throws IOException {
        atlasReportService.uploadStockItemsFileToAtlas();
        return ResponseEntity.ok("stock_items file uploaded to Atlas");
    }

    @PostMapping(path = "/upload-item-details-report-to-Atlas")
    @Operation(summary = "upload-item-details-report-to-Atlas", operationId = "uploadItemDetailsReport")
    public ResponseEntity<String> generateItemDetailsReport() throws IOException {
        atlasReportService.uploadItemDetailsFileToAtlas();
        return ResponseEntity.ok("item_details file uploaded to Atlas");
    }

    @PostMapping(path = "/upload-stock-item-events-report-to-Atlas")
    @Operation(summary = "upload stock-item-events report to Atlas", operationId = "uploadStockItemEventsReport")
    public ResponseEntity<String> generateStockItemEventsReport() throws IOException {
        atlasReportService.uploadStockItemEventsFileToAtlas();
        return ResponseEntity.ok("stock_item_events file uploaded to Atlas");
    }
}
