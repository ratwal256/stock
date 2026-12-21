package dk.nuuday.smrbo.stock.services.facade;

import dk.nuuday.smrbo.iris.IrisItemCatalogApi;
import dk.nuuday.smrbo.iris.IrisStockApi;
import dk.nuuday.smrbo.model.iris.IrisBulkRequest;
import dk.nuuday.smrbo.model.iris.IrisBulkResponse;
import dk.nuuday.smrbo.model.iris.IrisItem;
import dk.nuuday.smrbo.model.iris.IrisItemAvailability;
import dk.nuuday.smrbo.model.iris.IrisItemCatalogResponse;
import dk.nuuday.smrbo.model.iris.IrisStock;
import dk.nuuday.smrbo.model.iris.IrisStockResponse;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.ItemGroupRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class IrisServiceFacade {
    private final IrisStockApi stockApi;
    private final IrisItemCatalogApi irisItemCatalogApi;
    private final ItemGroupRepository itemGroupRepository;
    private final ItemDetailsRepository itemDetailsRepository;

    public Optional<IrisStock> getStockItemByItemNumber(final String itemNumber) {
        try {
            final var stockItemByItemNumber = stockApi.findStockItemByItemNumber(itemNumber);
            log.info("getStockItemByItemNumber: {} - {}", itemNumber, stockItemByItemNumber.getResult());
            if (stockItemByItemNumber.getResult() == IrisStockResponse.ResultEnum.SUCCESS
                && !stockItemByItemNumber.getIrisStock().isEmpty()) {

                return Optional.of(stockItemByItemNumber.getIrisStock().get(0));
            }
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() != HttpStatus.NOT_FOUND) {
                log.error("Failed to get stock item {}", itemNumber, e);
            }
        }
        return Optional.empty();
    }

    public List<IrisItemAvailability> getItemAvailability(final List<String> items) {
        final var request = items.stream().map(item -> new IrisBulkRequest().itemNumber(item)).toList();
        try {
            final var itemAvailabilities = stockApi.bulkLookupByItemNumber(request);

            if (itemAvailabilities.getResult() == IrisBulkResponse.ResultEnum.SUCCESS &&
                !itemAvailabilities.getAvailableInStock().isEmpty()) {
                return itemAvailabilities.getAvailableInStock();
            }

        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                return Collections.emptyList();
            }
            log.error("Error doing bulk lookup in IRIS", e);
        }
        return Collections.emptyList();
    }

    @Cacheable(value = "iris_item_itemnumber", key = "#itemNumber")
    public Optional<IrisItem> getIrisItemByItemNumber(final String itemNumber) {
        try {
            final var irisItemByItemNumber = irisItemCatalogApi.findIrisItemByItemNumber(itemNumber);
            log.info("irisItemByItemNumber: {} - {}", itemNumber, irisItemByItemNumber.getResult());
            if (irisItemByItemNumber.getResult() == IrisItemCatalogResponse.ResultEnum.SUCCESS
                && irisItemByItemNumber.getIrisItems().size() == 1) {
                return Optional.of(irisItemByItemNumber.getIrisItems().get(0));
            }
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() != HttpStatus.NOT_FOUND) {
                log.error("Failed to get product catalog item {}", itemNumber, e);
            }
        }
        return Optional.empty();
    }

    @Cacheable(value = "iris_item_ean", key = "#ean")
    public Optional<IrisItem> getIrisItemByEan(final String ean) {
        try {
            final var irisItemByEan = irisItemCatalogApi.findIrisItemByEan(ean);
            log.info("irisItemByEan: {} - {}", ean, irisItemByEan.getResult());
            if (irisItemByEan.getResult() == IrisItemCatalogResponse.ResultEnum.SUCCESS
                && irisItemByEan.getIrisItems().size() == 1) {
                return Optional.of(irisItemByEan.getIrisItems().get(0));
            }
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() != HttpStatus.NOT_FOUND) {
                log.error("Failed to get product catalog item {}", ean, e);
            }
        }
        return Optional.empty();
    }

    @Cacheable(value = "iris_item_itemgroup", key = "#itemGroup")
    public List<IrisItem> getProductCatalogByItemGroup(final String itemGroup) {
        try {
            final var irisItemsByItemGroup = irisItemCatalogApi.findIrisItemsByItemGroup(itemGroup);
            log.info("irisItemsByItemGroup: {} - count {}", itemGroup, irisItemsByItemGroup.getIrisItems().size());
            if (irisItemsByItemGroup.getResult() == IrisItemCatalogResponse.ResultEnum.SUCCESS) {
                return irisItemsByItemGroup.getIrisItems();
            }
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() != HttpStatus.NOT_FOUND) {
                log.error("Failed to get product catalog items {}", itemGroup, e);
            }
        }
        return Collections.emptyList();
    }

    @Scheduled(cron = "${iris.update.item.details.cron}")
    public void importFromIrisProductCatalog() {

        // get stock items as a map with itemNumber as key
        final Map<String, IrisStock> stockItems = stockApi.getAllStockItems().getIrisStock()
            .stream()
            .collect(Collectors.toMap(IrisStock::getItemNumber, Function.identity()));

        final var itemGroups = itemGroupRepository.findAll();
        for (final var itemGroup : itemGroups) {
            final var irisItems = getProductCatalogByItemGroup(itemGroup.getItemGroup());

            final var irisItemDetails = irisItems.stream()
                .map(irisItem -> {
                    final var itemDetail = new ItemDetail();
                    itemDetail.setItemNumber(irisItem.getItemNumber());
                    itemDetail.setItemGroup(irisItem.getItemGroup());
                    itemDetail.setItemGroupDescription(irisItem.getProductGroupCard());
                    itemDetail.setDescription(irisItem.getDescription());
                    itemDetail.setAutomaticReplenishment(false);
                    itemDetail.setManualReplenishmentAllowed(false);

                    if (stockItems.containsKey(irisItem.getItemNumber())) {
                        final var stockItem = stockItems.get(irisItem.getItemNumber());
                        itemDetail.setManufacturer(stockItem.getManufacturer());
                    }

                    if (irisItem.getSerialNumber() != null && irisItem.getSerialNumber().equalsIgnoreCase("ja")) {
                        final var itemSerialType = mapItemDetailType(irisItem.getSerialNumberCatagory());
                        itemDetail.setItemSerialType(itemSerialType);
                    } else {
                        itemDetail.setItemSerialType(ItemDetailType.NONE);
                    }

                    if (irisItem.getEanKode() != null) {
                        itemDetail.setEan(irisItem.getEanKode());
                    } else {
                        log.warn("No EAN found for item {}", irisItem.getItemNumber());
                    }

                    if (StringUtils.isNotBlank(irisItem.getEanKode2())) {
                        itemDetail.setEan2(irisItem.getEanKode2());
                    } else {
                        itemDetail.setEan2(null);
                    }

                    final var productType = StringUtils.isNoneEmpty(irisItem.getProductType()) ? irisItem.getProductType() : irisItem.getMobilItemType();
                    itemDetail.setProductType(productType);

                    itemDetail.setCostPrice(irisItem.getItemCost());
                    itemDetail.setAssortmentStatus(AssortmentStatus.UNDER_INTRO);

                    return itemDetail;
                })
                .toList();
            irisItemDetails.forEach(irisData -> {
                final var itemDetails = itemDetailsRepository.findById(irisData.getItemNumber()).orElse(null);
                if (itemDetails != null) {
                    if (irisData.getManufacturer() != null && !Objects.equals(itemDetails.getManufacturer(), irisData.getManufacturer())) {
                        log.info("Manufacturer changed for item {} from {} to {}", irisData.getItemNumber(), itemDetails.getManufacturer(), irisData.getManufacturer());
                        itemDetails.setManufacturer(irisData.getManufacturer());
                    }
                    if (!Objects.equals(itemDetails.getEan(), irisData.getEan())) {
                        log.info("EAN changed for item {} from {} to {}", irisData.getItemNumber(), itemDetails.getEan(), irisData.getEan());
                        itemDetails.setEan(irisData.getEan());
                    }
                    if (!Objects.equals(itemDetails.getEan2(), irisData.getEan2())) {
                        log.info("EAN2 changed for item {} from {} to {}", irisData.getItemNumber(), itemDetails.getEan2(), irisData.getEan2());
                        itemDetails.setEan2(irisData.getEan2());
                    }
                    if (!Objects.equals(itemDetails.getDescription(), irisData.getDescription())) {
                        log.info("Description changed for item {} from {} to {}", irisData.getItemNumber(), itemDetails.getDescription(), irisData.getDescription());
                        itemDetails.setDescription(irisData.getDescription());
                    }
                    if (!Objects.equals(itemDetails.getItemGroupDescription(), irisData.getItemGroupDescription())) {
                        log.info("Item group description changed for item {} from {} to {}", irisData.getItemNumber(), itemDetails.getItemGroupDescription(), irisData.getItemGroupDescription());
                        itemDetails.setItemGroupDescription(irisData.getItemGroupDescription());
                    }
                    if (!Objects.equals(itemDetails.getItemGroup(), irisData.getItemGroup())) {
                        log.info("Item group changed for item {} from {} to {}", irisData.getItemNumber(), itemDetails.getItemGroup(), irisData.getItemGroup());
                        itemDetails.setItemGroup(irisData.getItemGroup());
                    }
                    if (!Objects.equals(itemDetails.getItemSerialType(), irisData.getItemSerialType())) {
                        log.info("IRIS Changed serial type changed for item {} from {} to {}, but we did not update", irisData.getItemNumber(), itemDetails.getItemSerialType(), irisData.getItemSerialType());
                    }
                    if (!Objects.equals(itemDetails.getCostPrice() == null ? null : itemDetails.getCostPrice().setScale(2, RoundingMode.HALF_UP),
                        irisData.getCostPrice() == null ? null : irisData.getCostPrice().setScale(2, RoundingMode.HALF_UP))) {
                        log.info("Cost price changed for item {} from {} to {}", irisData.getItemNumber(), itemDetails.getCostPrice(), irisData.getCostPrice());
                        itemDetails.setCostPrice(irisData.getCostPrice());
                    }
                    if (!Objects.equals(itemDetails.getProductType(), irisData.getProductType())) {
                        log.info("Product type changed for item {} from {} to {}", irisData.getItemNumber(), itemDetails.getProductType(), irisData.getProductType());
                        itemDetails.setProductType(irisData.getProductType());
                    }
                    itemDetailsRepository.save(itemDetails);

                } else {
                    itemDetailsRepository.save(irisData);
                }
            });
        }
    }

    private ItemDetailType mapItemDetailType(final String serialNumberCategory) {
        if (serialNumberCategory == null) {
            return ItemDetailType.NONE;
        }

        return switch (serialNumberCategory.toLowerCase()) {
            case "bundle purchased", "terminal" -> ItemDetailType.IMEI;
            case "icc icc", "sim inactive converted", "sim inactive parent", "sim inactive", "sim active converted", "sim active parent", "sim active", "lot icc icc" ->
                ItemDetailType.ICCID;
            case "mac12" -> ItemDetailType.MAC_ADDRESS;
            case "no_data_outscan", "mac og serialno", "serial16", "serial15", "serial14", "serial13", "serial12", "serial11", "serial10", "serial" ->
                ItemDetailType.SERIALNO;
            default -> ItemDetailType.NONE;
        };
    }
}

