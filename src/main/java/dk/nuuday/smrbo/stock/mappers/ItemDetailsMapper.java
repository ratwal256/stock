package dk.nuuday.smrbo.stock.mappers;

import dk.nuuday.smrbo.model.iris.IrisItem;
import dk.nuuday.smrbo.model.iris.IrisStock;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.ItemGroup;
import dk.nuuday.smrbo.stock.model.item.ItemDetails;
import dk.nuuday.smrbo.stock.model.item.ItemDetailsUpdateRequest;
import dk.nuuday.smrbo.stock.model.item.ItemGroups;
import lombok.NonNull;
import org.apache.commons.lang3.StringUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.time.LocalDate;
import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = org.mapstruct.ReportingPolicy.IGNORE)
public interface ItemDetailsMapper {

    @Mapping(target = "eanOverrides", ignore = true)
    @Mapping(target = "currentValue", ignore = true)
    @Mapping(target = "itemNumber", source = "irisItem.itemNumber")
    @Mapping(target = "itemGroup", source = "irisItem.itemGroup")
    @Mapping(target = "ean", source = "irisItem.eanKode")
    @Mapping(target = "ean2", source = "irisItem.eanKode2")
    @Mapping(target = "itemGroupDescription", source = "irisItem.productGroupCard")
    @Mapping(target = "description", source = "irisItem.description")
    @Mapping(target = "manufacturer", source = "itemDetail.manufacturer")
    @Mapping(target = "costPrice", source = "itemDetail.costPrice")
    @Mapping(target = "productType", expression = "java(getProductType(irisItem))")
    @Mapping(target = "availabilityDate", expression = "java(getAvailabilityDate(irisStock))")
    @Mapping(target = "backOrderReserveCount", expression = "java(getReservedCount(itemDetail))")
    @Mapping(target = "preBackOrderDeliveryOption", source = "itemDetail.preBackOrderDeliveryOption")
    ItemDetails itemDetailToItemDetails(ItemDetail itemDetail, IrisItem irisItem, IrisStock irisStock);

    default ItemDetail updateRequestToItemDetail(ItemDetailsUpdateRequest itemDetailsUpdateRequest, ItemDetail itemDetail) {
        if (itemDetailsUpdateRequest.getAutomaticReplenishment() != null) {
            itemDetail.setAutomaticReplenishment(itemDetailsUpdateRequest.getAutomaticReplenishment());
        }
        if (itemDetailsUpdateRequest.getManualReplenishmentAllowed() != null) {
            itemDetail.setManualReplenishmentAllowed(itemDetailsUpdateRequest.getManualReplenishmentAllowed());
        }
        if (itemDetailsUpdateRequest.getReplacedByItemNumber() != null) {
            itemDetail.setReplacedByItemNumber(itemDetailsUpdateRequest.getReplacedByItemNumber());
        }
        if (itemDetailsUpdateRequest.getReplacesItemNumber() != null) {
            itemDetail.setReplacesItemNumber(itemDetailsUpdateRequest.getReplacesItemNumber());
        }
        if (itemDetailsUpdateRequest.getItemReturnTo() != null) {
            itemDetail.setItemReturnTo(itemDetailsUpdateRequest.getItemReturnTo());
        }
        if (itemDetailsUpdateRequest.getBackOrderAllow() != null) {
            itemDetail.setBackOrderAllow(itemDetailsUpdateRequest.getBackOrderAllow());
        }
        if (itemDetailsUpdateRequest.getBackOrderAlwaysAllow() != null) {
            itemDetail.setBackOrderAlwaysAllow(itemDetailsUpdateRequest.getBackOrderAlwaysAllow());
        }
        if (itemDetailsUpdateRequest.getBackOrderMaxCount() != null) {
            itemDetail.setBackOrderMaxCount(itemDetailsUpdateRequest.getBackOrderMaxCount());
        }
        if (itemDetailsUpdateRequest.getBackOrderFromDate() != null) {
            itemDetail.setBackOrderFromDate(itemDetailsUpdateRequest.getBackOrderFromDate());
        }
        if (itemDetailsUpdateRequest.getBackOrderToDate() != null) {
            itemDetail.setBackOrderToDate(itemDetailsUpdateRequest.getBackOrderToDate());
        }
        if (itemDetailsUpdateRequest.getAssortmentStatus() != null) {
            itemDetail.setAssortmentStatus(itemDetailsUpdateRequest.getAssortmentStatus());
        }
        if (itemDetailsUpdateRequest.getItemSerialType() != null) {
            itemDetail.setItemSerialType(itemDetailsUpdateRequest.getItemSerialType());
        }
        if (itemDetailsUpdateRequest.getComment() != null) {
            itemDetail.setComment(itemDetailsUpdateRequest.getComment());
        }
        if (itemDetailsUpdateRequest.getPreBackOrderDeliveryOption() != null) {
            itemDetail.setPreBackOrderDeliveryOption(itemDetailsUpdateRequest.getPreBackOrderDeliveryOption());
        }
        return itemDetail;
    }

    default String getProductType(IrisItem irisItem) {
        return irisItem != null ? calculateProductType(irisItem) : null;
    }

    default Integer getReservedCount(ItemDetail itemDetail) {
        if (itemDetail != null && Boolean.TRUE.equals(itemDetail.getBackOrderAllow())) {
            return itemDetail.getBackOrderReserveCount() != null ? itemDetail.getBackOrderReserveCount() : 0;
        }
        return null;
    }

    private static String calculateProductType(@NonNull IrisItem irisItem) {
        return StringUtils.isNoneEmpty(irisItem.getProductType()) ? irisItem.getProductType() : irisItem.getMobilItemType();
    }

    default LocalDate getAvailabilityDate(IrisStock irisStock) {
        return irisStock != null ? irisStock.getAvailabilityDate() : null;
    }

    ItemDetail updateItemDetailsToItemDetail(ItemDetails itemDetails);

    List<ItemGroups> itemGroupToItemGroups(List<ItemGroup> itemGroup);

    List<ItemGroup> itemGroupsToItemGroup(List<ItemGroups> itemGroups);

    ItemDetails itemDetailToItemDetails(ItemDetail itemDetail);

}
