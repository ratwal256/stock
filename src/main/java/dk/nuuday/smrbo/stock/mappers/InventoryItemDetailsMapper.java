package dk.nuuday.smrbo.stock.mappers;

import dk.nuuday.smrbo.stock.model.inventory.InventoryItemDetails;
import dk.nuuday.smrbo.stock.model.item.ItemDetails;
import dk.nuuday.smrbo.stock.model.item.UnitDetails;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import javax.annotation.Nullable;

@Mapper(componentModel = "spring")
public interface InventoryItemDetailsMapper {

    @Mapping(target = "quantity", expression = "java(0)")
    @Mapping(target = "countedQuantity", expression = "java(0)")
    @Mapping(target = "itemNumber", source = "itemDetail.itemNumber")
    @Mapping(target = "description", source = "itemDetail.description")
    @Mapping(target = "ean", source = "itemDetail.ean")
    @Mapping(target = "itemGroup", source = "itemDetail.itemGroup")
    @Mapping(target = "itemGroupDescription", source = "itemDetail.itemGroupDescription")
    @Mapping(target = "assortmentStatus", source = "itemDetail.assortmentStatus")
    @Mapping(target = "location", source = "unitDetails.location")
    @Mapping(target = "storeId", source = "unitDetails.storeId")
    @Mapping(target = "status", source = "unitDetails.statusType")
    @Mapping(target = "serialType", source = "itemDetail.itemSerialType")
    @Mapping(target = "serialValue", source = "unitDetails.serialDetail.value")
    InventoryItemDetails toInventoryItemDetails(ItemDetails itemDetail, @Nullable UnitDetails unitDetails);
}
