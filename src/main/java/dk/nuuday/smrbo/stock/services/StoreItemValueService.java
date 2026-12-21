package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.stock.entities.StoreItemValue;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.repositories.StoreItemValueRepository;
import jakarta.annotation.Nonnull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Nullable;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@Slf4j
@RequiredArgsConstructor
public class StoreItemValueService {
    private final StoreItemValueRepository storeItemValueRepository;
    private final StockItemRepository stockItemRepository;
    private final ItemDetailsRepository itemDetailsRepository;

    @Transactional
    public BigDecimal getCurrentAverageValue(@Nonnull String itemNumber, @Nullable Integer storeId) throws InternalErrorException {
        log.info("Getting current average value for itemNumber {} in storeId {}", itemNumber, storeId);
        if (storeId == null) {
            return storeItemValueRepository.findAverageValue(itemNumber).orElse(BigDecimal.ZERO);
        } else {
            var currentValue = storeItemValueRepository.findByItemNumberAndStoreId(itemNumber, storeId);
            if (currentValue.isEmpty()) {
                updateStoreItemValue(itemNumber, storeId);
                currentValue = storeItemValueRepository.findByItemNumberAndStoreId(itemNumber, storeId);
            }
            return currentValue.map(StoreItemValue::getAverageCostPrice)
                .orElse(BigDecimal.ZERO);
        }
    }

    public void setStoreItemValue(@Nonnull String itemNumber, @Nonnull Integer storeId, @Nonnull BigDecimal averageCostPrice) {
        final var storeItemValue = storeItemValueRepository.findByItemNumberAndStoreId(itemNumber, storeId)
            .orElse(StoreItemValue.builder()
                .itemNumber(itemNumber)
                .storeId(storeId)
                .averageCostPrice(averageCostPrice)
                .build());

        storeItemValue.setAverageCostPrice(averageCostPrice);
        storeItemValueRepository.save(storeItemValue);
    }

    @Transactional
    public void updateStoreItemValue(String itemNumber, Integer storeId) throws InternalErrorException {
        final var calculatedAverageCostPrice = stockItemRepository.getAverageCostPrice(itemNumber, storeId, StatusType.INCLUDE_IN_STATUS);

        final var averageCostPrice = calculatedAverageCostPrice != null ? calculatedAverageCostPrice.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;

        log.info("Updating store item value for itemNumber {} in storeId {} to {}", itemNumber, storeId, averageCostPrice);

        final var storeItemValue = storeItemValueRepository.findByItemNumberAndStoreId(itemNumber, storeId)
            .orElse(StoreItemValue.builder()
                .itemNumber(itemNumber)
                .storeId(storeId)
                .averageCostPrice(averageCostPrice)
                .build());

        storeItemValue.setAverageCostPrice(averageCostPrice);
        storeItemValueRepository.save(storeItemValue);

        final var itemDetails = itemDetailsRepository.findFirstByItemNumber(itemNumber)
            .orElseThrow(() -> new InternalErrorException("Item details not found for item number: " + itemNumber));

        if (itemDetails.getItemSerialType() == ItemDetailType.NONE) {
            log.info("Item number {} is not serialized, setting currentValue to averageCostPrice {} in storeId {}", itemNumber, averageCostPrice, storeId);
            stockItemRepository.setCurrentValue(itemNumber, storeId, averageCostPrice, StatusType.INCLUDE_IN_STATUS);
            stockItemRepository.setFinancialCurrentValue(itemNumber, storeId, averageCostPrice, StatusType.INCLUDE_IN_STATUS);
        }
    }
}
