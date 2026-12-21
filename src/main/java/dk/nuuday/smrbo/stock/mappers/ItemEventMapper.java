package dk.nuuday.smrbo.stock.mappers;

import dk.nuuday.smrbo.events.stock.ItemRemoveEvent;
import dk.nuuday.smrbo.events.stock.ItemReturnEvent;
import dk.nuuday.smrbo.events.stock.ReturnItem;
import dk.nuuday.smrbo.stock.model.item.RemoveItemsRequest;
import dk.nuuday.smrbo.stock.model.returns.Item;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ItemEventMapper {
    @Mapping(target = "rootReference", source = "request.reference")
    ItemReturnEvent returnItemToEvent(ReturnItemsRequest request);

    @Mapping(target = "serialDetails", source = "serialDetail")
    ReturnItem mapItemToReturnItem(Item item);

    ItemRemoveEvent removeItemToEvent(RemoveItemsRequest request);
}
