package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.model.iris.IrisItem;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.EanOverride;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ScanItemResponse;
import dk.nuuday.smrbo.stock.model.item.ScanItemResult;
import dk.nuuday.smrbo.stock.model.item.UnitDetails;
import dk.nuuday.smrbo.stock.repositories.EanOverrideRepository;
import dk.nuuday.smrbo.stock.services.facade.IrisServiceFacade;
import dk.nuuday.smrbo.stock.utils.SerialDetailUtils;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.Nullable;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class ItemScannerService {
    private final IrisServiceFacade irisServiceFacade;
    private final StoreItemService storeItemService;
    private final EanOverrideRepository eanOverrideRepository;
    private final Tracer tracer;

    public ScanItemResponse scanItem(@NotNull final String identifierString, @Nullable final Integer storeId) throws InternalErrorException {
        final String identifier = StringUtils.trimAllWhitespace(identifierString);
        if (SerialDetailUtils.isValidImei(identifier)) {
            log.info("Identifier {} is a valid IMEI number", identifier);

            final List<StockItemDetail> stockItemDetailList = storeItemService.getStockItemDetails(ItemDetailType.IMEI, identifier);

            if (stockItemDetailList.isEmpty()) {
                return ScanItemResponse.builder()
                    .trackingId(getTrackingId())
                    .result(Result.SUCCESS)
                    .scanResult(ScanItemResult.UNKNOWN_IMEI)
                    .message("IMEI number detected but not found in stock")
                    .build();
            }

            var stockItem = stockItemDetailList.get(0).getStockItem();
            final UnitDetails unitDetails = storeItemService.getUnitDetails(stockItem);

            return ScanItemResponse.builder()
                .trackingId(getTrackingId())
                .result(Result.SUCCESS)
                .scanResult(ScanItemResult.ITEM_UNIT_FOUND)
                .message("IMEI number detected and found in stock")
                .unitDetails(unitDetails)
                .itemDetails(storeItemService.itemDetailsBuilder(stockItem.getItemNumber(), storeId))
                .build();
        }

        final var itemNumberFromEan = eanOverrideRepository.findByEan(identifier)
            .map(EanOverride::getItemNumber)
            .orElse(irisServiceFacade.getIrisItemByEan(identifier)
                .map(IrisItem::getItemNumber)
                .orElse(null));

        if (itemNumberFromEan != null) {
            log.info("Identifier {} is a valid EAN number, IRIS item number is {}", identifier, itemNumberFromEan);

            final var itemDetail = storeItemService.itemDetailsBuilder(itemNumberFromEan, storeId);
            if (itemDetail.getItemSerialType() == ItemDetailType.IMEI) {
                return ScanItemResponse.builder()
                    .trackingId(getTrackingId())
                    .result(Result.SUCCESS)
                    .scanResult(ScanItemResult.SCAN_IMEI_NO)
                    .itemDetails(itemDetail)
                    .message("EAN scanned but IMEI required to get unit details")
                    .build();
            } else if (itemDetail.getItemSerialType() == ItemDetailType.SERIALNO) {
                return ScanItemResponse.builder()
                    .trackingId(getTrackingId())
                    .result(Result.SUCCESS)
                    .scanResult(ScanItemResult.SCAN_SERIAL_NO)
                    .itemDetails(itemDetail)
                    .message("EAN scanned but serial number required to get unit details")
                    .build();
            }

            return ScanItemResponse.builder()
                .trackingId(getTrackingId())
                .result(Result.SUCCESS)
                .scanResult(ScanItemResult.ITEM_FOUND)
                .itemDetails(itemDetail)
                .message("EAN scanned but serial number required to get unit details")
                .build();
        }

        if (SerialDetailUtils.isValidMac(identifier)) {
            log.info("Identifier {} is a valid MAC address", identifier);

            final List<StockItemDetail> stockItemDetailList = storeItemService.getStockItemDetails(ItemDetailType.MAC_ADDRESS, identifier);

            if (stockItemDetailList.isEmpty()) {
                return ScanItemResponse.builder()
                    .trackingId(getTrackingId())
                    .result(Result.SUCCESS)
                    .scanResult(ScanItemResult.UNKNOWN_ITEM)
                    .message("Mac address detected but not found in stock")
                    .build();
            }

            var stockItem = stockItemDetailList.get(0).getStockItem();
            final UnitDetails unitDetails = storeItemService.getUnitDetails(stockItem);

            return ScanItemResponse.builder()
                .trackingId(getTrackingId())
                .result(Result.SUCCESS)
                .scanResult(ScanItemResult.ITEM_UNIT_FOUND)
                .message("IMEI number detected and found in stock")
                .unitDetails(unitDetails)
                .itemDetails(storeItemService.itemDetailsBuilder(stockItem.getItemNumber(), storeId))
                .build();
        }


        log.info("Last option, identifier {} is a valid serial number", identifier);
        final List<StockItemDetail> stockItemDetailList = storeItemService.getStockItemDetails(ItemDetailType.SERIALNO, identifier);

        if (stockItemDetailList.isEmpty()) {
            return ScanItemResponse.builder()
                .trackingId(getTrackingId())
                .result(Result.SUCCESS)
                .scanResult(isValidEAN(identifier) ? ScanItemResult.UNKNOWN_EAN : ScanItemResult.UNKNOWN_ITEM)
                .message("Could not find any item or unit using the identifier")
                .build();
        }

        var stockItem = stockItemDetailList.get(0).getStockItem();
        final UnitDetails unitDetails = storeItemService.getUnitDetails(stockItem);
        log.info("Serial number detected and found in stock, item number is {}", stockItem.getItemNumber());

        return ScanItemResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .scanResult(ScanItemResult.ITEM_UNIT_FOUND)
            .message("Serial number detected and found in stock")
            .unitDetails(unitDetails)
            .itemDetails(storeItemService.itemDetailsBuilder(stockItem.getItemNumber(), storeId))
            .build();

    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }

    private boolean isValidEAN(@NotNull String eanString) {
        var ean = eanString.length() == 12 ? "0" + eanString : eanString;

        // Check if the input is a numeric string of length 8, 12, or 13
        if (ean.length() != 13 || !ean.matches("\\d+")) {
            return false;
        }

        // Calculate the checksum digit
        int sum = 0;
        for (int i = 0; i < ean.length() - 1; i++) {
            int digit = Character.getNumericValue(ean.charAt(i));
            sum += (i % 2 == 0) ? digit : digit * 3;
        }
        int checksum = (10 - (sum % 10)) % 10;

        // Compare the calculated checksum with the last digit of the input
        int lastDigit = Character.getNumericValue(ean.charAt(ean.length() - 1));
        return checksum == lastDigit;
    }

}
