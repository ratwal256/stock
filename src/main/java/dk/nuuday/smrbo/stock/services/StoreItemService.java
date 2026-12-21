package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.model.shipping.SerialDetails;
import dk.nuuday.smrbo.model.shipping.StoreShipment;
import dk.nuuday.smrbo.model.shipping.StoreShipmentItem;
import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.EanOverride;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.mappers.ItemDetailsMapper;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.Inventory;
import dk.nuuday.smrbo.stock.model.item.InventoryItem;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemDetails;
import dk.nuuday.smrbo.stock.model.item.ItemGroups;
import dk.nuuday.smrbo.stock.model.item.ItemInventoryResponse;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.item.StoreItem;
import dk.nuuday.smrbo.stock.model.item.StoreItemEnRoute;
import dk.nuuday.smrbo.stock.model.item.UnitDetails;
import dk.nuuday.smrbo.stock.model.stock.StoreItemOverview;
import dk.nuuday.smrbo.stock.model.stock.StoreItemSupplyByStatus;
import dk.nuuday.smrbo.stock.model.store.StoreStatus;
import dk.nuuday.smrbo.stock.model.store.UpdateStoreStatusResponse;
import dk.nuuday.smrbo.stock.repositories.EanOverrideRepository;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.ItemGroupRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemDetailRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.facade.IrisServiceFacade;
import dk.nuuday.smrbo.stock.services.facade.ShippingFacadeService;
import dk.nuuday.smrbo.stock.services.facade.StoreFacadeService;
import jakarta.annotation.Nonnull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static dk.nuuday.smrbo.platform.rest.validation.Result.SUCCESS;
import static dk.nuuday.smrbo.stock.controllers.ItemController.ITEM_NOT_FOUND_ERROR;

@Service
@Slf4j
@RequiredArgsConstructor
public class StoreItemService {
    private final ItemDetailsRepository itemDetailsRepository;
    private final ItemGroupRepository itemGroupRepository;
    private final IrisServiceFacade irisServiceFacade;

    private final ItemDetailsMapper itemDetailsMapper;
    private final StockItemDetailRepository stockItemDetailRepository;
    private final ShippingFacadeService shippingFacadeService;
    private final StockItemRepository stockItemRepository;
    private final StoreFacadeService storeFacadeService;
    private final StoreItemValueService storeItemValueService;
    private final EanOverrideRepository eanOverrideRepository;

    public List<StoreItem> itemsInStock(final Integer storeId, final List<String> itemNumbers, final StatusType status) {
        final var localStoreItems = getStoreItemOverview(storeId, itemNumbers, status);
        if (localStoreItems.isEmpty()) {
            return Collections.emptyList();
        }
        final var storeItemList = new ArrayList<StoreItem>();

        for (var localStoreItem : localStoreItems) {
            final var serialDetails = new ArrayList<SerialDetail>();
            if (localStoreItem.getSerialType() != null) {
                var serialDetail = new SerialDetail();
                serialDetail.setType(localStoreItem.getSerialType());
                serialDetail.setValue(localStoreItem.getSerialValue());
                serialDetails.add(serialDetail);
            }
            var storeItem = StoreItem.builder()
                .stockItemId(localStoreItem.getStockItemId())
                .storeId(localStoreItem.getStoreId())
                .itemNumber(localStoreItem.getItemNumber())
                .location(localStoreItem.getLocation())
                .status(localStoreItem.getStatus())
                .items(serialDetails)
                .build();
            storeItemList.add(storeItem);
        }
        return storeItemList;
    }

    public List<StoreItemEnRoute> itemsInTransit(final Integer storeId, final String itemNumber) {
        final var itemsInTransit = new ArrayList<StoreItemEnRoute>();
        final var storeShipments = shippingFacadeService.itemsInTransit(storeId);

        filterByItemNumber(itemNumber, storeShipments);

        for (final StoreShipment storeShipment : storeShipments) {
            final var items = new ArrayList<SerialDetails>();
            for (final StoreShipmentItem storeShipmentItem : storeShipment.getItems()) {
                if (!storeShipmentItem.getSerialType().equals(StoreShipmentItem.SerialTypeEnum.NONE)) {
                    items.addAll(storeShipmentItem.getExpectedSerialDetails());
                }
            }

            final var itemInTransit = StoreItemEnRoute.builder()
                .items(items)
                .totalExpectedItems(items.size())
                .status(storeShipment.getStatus())
                .expectedDeliveryDate(storeShipment.getExpectedDeliveryDate())
                .shipmentId(storeShipment.getStoreShipmentId())
                .trackingNumber(storeShipment.getTrackingNumber())
                .storeId(storeShipment.getStoreId())
                .build();
            itemsInTransit.add(itemInTransit);
        }
        return itemsInTransit;
    }

    public ItemInventoryResponse storeItemInventory(final String itemGroupId,
                                                    final Integer storeId,
                                                    final StatusType status,
                                                    final String searchTerm,
                                                    final AssortmentStatus assortmentStatus,
                                                    final PageRequest page) {

        final var includeRemoveStatuses = status != null && StatusType.REMOVE_STATUSES.contains(status) ? StatusType.REMOVE_STATUSES : new ArrayList<StatusType>();

        final var result = itemDetailsRepository.getStoreInventoryList(storeId, status, itemGroupId, assortmentStatus, convertSearchTerm(searchTerm), includeRemoveStatuses, page);
        return itemInventoryResponse(storeId, result, status);
    }

    @Nullable
    private static String convertSearchTerm(String input) {
        if (input != null) {
            return "%" + input + "%";
        }
        return null;
    }

    private ItemInventoryResponse itemInventoryResponse(Integer storeId, Page<InventoryItem> result, final StatusType status) {
        final var itemNumbers = result.getContent().stream()
            .map(inventoryItem -> inventoryItem.getItemDetails().getItemNumber())
            .toList();
        final var inventoryList = new ArrayList<Inventory>();
        final var localStoreItems = itemsInStock(storeId, itemNumbers, status);
        for (var content : result.getContent()) {
            final var itemDetails = itemDetailsMapper.itemDetailToItemDetails(content.getItemDetails());
            var storeItemsMap = new HashMap<Integer, Map<StatusType, List<StoreItem>>>();
            Map<Integer, List<StoreItem>> storeItems = localStoreItems.stream()
                .filter(stockItem -> stockItem.getItemNumber().equals(itemDetails.getItemNumber())).collect(Collectors.groupingBy(StoreItem::getStoreId));

            storeItems.forEach((key, value) -> {
                var itemsWithStatus = value.stream()
                    .filter(stockItem -> stockItem.getItemNumber().equals(itemDetails.getItemNumber()))
                    .collect(Collectors.groupingBy(StoreItem::getStatus));
                storeItemsMap.put(key, itemsWithStatus);
            });

            final var inventory = Inventory.builder()
                .itemDetails(itemDetails)
                .inStock(content.getInStock())
                .storeItems(storeItemsMap)
                .build();
            inventoryList.add(inventory);
        }

        if (inventoryList.isEmpty()) {
            return ItemInventoryResponse.builder()
                .message("no items found")
                .result(SUCCESS)
                .inventoryList(inventoryList)
                .build();
        }
        return ItemInventoryResponse.builder()
            .message("items found")
            .result(SUCCESS)
            .inventoryList(inventoryList)
            .pageNumber(result.getNumber())
            .pageSize(result.getSize())
            .totalNumberOfItems(result.getTotalElements())
            .totalNumberOfPages(result.getTotalPages())
            .lastPage(result.isLast())
            .build();
    }

    public ItemDetails itemDetailsBuilder(final String itemNumber) throws InternalErrorException {
        return itemDetailsBuilder(itemNumber, null);
    }

    public ItemDetails itemDetailsBuilder(final String itemNumber, final Integer storeId) throws InternalErrorException {
        var irisData = irisServiceFacade.getIrisItemByItemNumber(itemNumber).orElse(null);
        var irisStock = irisServiceFacade.getStockItemByItemNumber(itemNumber).orElse(null);
        var itemDetail = itemDetailsRepository.findById(itemNumber).orElse(null);
        ItemDetails itemDetails = itemDetailsMapper.itemDetailToItemDetails(itemDetail, irisData, irisStock);
        if (itemDetails != null) {
            itemDetails.setCurrentValue(storeItemValueService.getCurrentAverageValue(itemNumber, storeId));
            itemDetails.setEanOverrides(eanOverrideRepository.findAllByItemNumber(itemNumber).stream().map(EanOverride::getEan).toList());
        }
        return itemDetails;
    }

    public ItemDetails itemDetailsByEanBuilder(@Nonnull final String ean, @Nullable final Integer storeId) throws InternalErrorException {
        final var itemNumber = eanOverrideRepository.findByEan(ean)
                .map(EanOverride::getItemNumber)
                .orElse(null);

        var irisData = itemNumber != null ? irisServiceFacade.getIrisItemByItemNumber(itemNumber).orElse(null)
            : irisServiceFacade.getIrisItemByEan(ean).orElse(null);

        if (irisData == null) {
            return null;
        }

        var irisStock = irisServiceFacade.getStockItemByItemNumber(irisData.getItemNumber()).orElse(null);
        final var itemDetail = itemDetailsRepository.findById(irisData.getItemNumber()).orElse(null);
        final var itemDetails = itemDetailsMapper.itemDetailToItemDetails(itemDetail, irisData, irisStock);
        if (itemDetails != null) {
            itemDetails.setCurrentValue(storeItemValueService.getCurrentAverageValue(itemDetails.getItemNumber(), storeId));
            itemDetails.setEanOverrides(eanOverrideRepository.findAllByItemNumber(itemNumber).stream().map(EanOverride::getEan).toList());
        }
        return itemDetails;
    }

    public List<ItemGroups> getGroups() {
        final var itemGroupList = itemGroupRepository.findAllByOrderByDescriptionAsc();
        return itemDetailsMapper.itemGroupToItemGroups(itemGroupList);
    }

    public List<StockItemDetail> getStockItemDetails(final ItemDetailType type, final String value) {
        return stockItemDetailRepository.getStockItemDetailsByDetailInAndValueIn(List.of(type), List.of(value));
    }

    public UnitDetails getUnitDetails(final ItemDetailType type, final String value) throws InputErrorException, InternalErrorException {
        final List<StockItemDetail> stockItemDetailList = getStockItemDetails(type, value);

        final long notRemovedCount = stockItemDetailList.stream()
            .filter(stockItemDetail -> stockItemDetail.getStockItem().getRemoved() == null)
            .count();

        if (stockItemDetailList.size() > 1 && notRemovedCount != 1) {
            throw new InputErrorException("More than one item found");
        }

        if (stockItemDetailList.isEmpty()) {
            throw new InputErrorException(ITEM_NOT_FOUND_ERROR);
        }

        StockItem stockItem = stockItemDetailList.get(0).getStockItem();

        return getUnitDetails(stockItem);
    }

    public UnitDetails getUnitDetailsFromStockItemId(final Long stockItemId) throws InputErrorException, InternalErrorException {
        final var stockItem = stockItemRepository.findById(stockItemId).orElseThrow(() -> new InputErrorException(ITEM_NOT_FOUND_ERROR));
        return getUnitDetails(stockItem);
    }

    public UnitDetails getUnitDetails(final StockItem stockItem) throws InternalErrorException {
        final var itemNumber = stockItem.getItemNumber();
        final var location = stockItem.getLocation();
        final var statusType = stockItem.getStatus();
        final var stockItemEvents = stockItem.getItemEvents().stream().
            sorted(Comparator.comparing(StockItemEvent::getCreatedAt).reversed()).toList();

        final var store = storeFacadeService.getStore(stockItem.getStoreId());
        final var storeName = store != null ? store.getName() : "";

        final var itemDetails = itemDetailsBuilder(itemNumber);
        final var unitDetails = UnitDetails.builder()
            .stockItemId(stockItem.getId())
            .itemNumber(itemDetails.getItemNumber())
            .itemGroup(itemDetails.getItemGroup())
            .itemGroupDescription(itemDetails.getItemGroupDescription())
            .ean(itemDetails.getEan())
            .ean2(itemDetails.getEan2())
            .assortmentStatus(itemDetails.getAssortmentStatus())
            .statusType(statusType)
            .description(itemDetails.getDescription())
            .location(location)
            .storeId(stockItem.getStoreId())
            .storeName(storeName)
            .stockItemEvents(stockItemEvents)
            .added(stockItem.getAdded())
            .removed(stockItem.getRemoved())
            .build();

        if (stockItem.getItemDetails() != null && !stockItem.getItemDetails().isEmpty()) {
            unitDetails.setSerialDetail(SerialDetail.builder()
                .type(stockItem.getItemDetails().get(0).getDetail())
                .value(stockItem.getItemDetails().get(0).getValue())
                .build());
        }

        return unitDetails;
    }

    public List<StockItem> stockItems(final Integer storeId, final List<String> itemNumberList, final StatusType status) {
        return stockItemRepository.findAllByStoreIdAndItemNumberIn(storeId, itemNumberList, status);
    }

    public List<StoreItemOverview> getStoreItemOverview(final Integer storeId, final List<String> itemNumberList, final StatusType status) {
        final var includeRemoveStatues = status != null && StatusType.REMOVE_STATUSES.contains(status)
            ? StatusType.REMOVE_STATUSES : new ArrayList<StatusType>();

        return stockItemRepository.getStoreItemOverview(storeId, itemNumberList, status, includeRemoveStatues);
    }

    private static void filterByItemNumber(final String itemNumber, final List<StoreShipment> storeShipments) {
        // filter by itemNumber
        storeShipments.forEach(
            storeShipment -> storeShipment.getItems().removeIf(storeShipmentItem -> !storeShipmentItem.getItemNumber().equalsIgnoreCase(itemNumber))
        );
        storeShipments.removeIf(storeShipment -> storeShipment.getItems().isEmpty());
    }

    public ItemInventoryResponse findStoreItemAssortment(final String itemGroupId,
                                                         final Integer storeId,
                                                         final String searchTerm,
                                                         final Integer pageNumber,
                                                         final Integer pageSize,
                                                         final String sortBy,
                                                         final Sort.Direction sortDirection,
                                                         final List<AssortmentStatus> statuses) {

        final var sort = Sort.by("manualReplenishmentAllowed").descending()
            .and(Sort.by(new Sort.Order(sortDirection, sortBy)));

        final var page = PageRequest.of(pageNumber, pageSize, sort);

        final var result = itemDetailsRepository.findItemAssortmentDetails(storeId, itemGroupId, statuses, convertSearchTerm(searchTerm), page);

        return itemInventoryResponse(storeId, result, StatusType.SELLABLE);
    }

    public List<StoreItemSupplyByStatus> countItemByStatus(final Integer storeId, final String itemNumber) {
        return stockItemRepository.countItemByStatus(storeId, itemNumber);
    }

    public UpdateStoreStatusResponse updateStoreStatus(
        final Integer storeId,
        final StoreStatus status,
        final String trackingId) throws InputErrorException {

        log.info(">>> updateStoreStatus, storeId {}, status {}", storeId, status);

        final var store = storeFacadeService.getStore(storeId);

        if (store == null || !storeId.equals(store.getAoId())) {
            throw new InputErrorException("Invalid store ID: " + storeId);
        }

        final var updatedStore = storeFacadeService.updateStoreStatus(storeId, status);

        if (updatedStore == null) {
            throw new InputErrorException("Failed to update store status for store ID: " + storeId);
        }

        log.info("<<< updateStoreStatus");

        return UpdateStoreStatusResponse.builder()
            .result(Result.SUCCESS)
            .trackingId(trackingId)
            .message("Store status updated successfully")
            .build();
    }


}
