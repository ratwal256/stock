package dk.nuuday.smrbo.stock.mappers;

import dk.nuuday.smrbo.stock.entities.ReturnItem;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.item.RemoveItemsRequest;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.returns.Item;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ReturnItemsMapper {
    List<Item> mapStockItemsToItems(List<StockItem> stockItems);

    default Item stockItemToItem(StockItem stockItem) {
        String reference = null;
        if (stockItem.getItemEvents() != null) {
            reference = stockItem.getItemEvents().stream().filter(stockItemEvent -> {
                return stockItemEvent.getEvent().equals(ItemEventType.OWNED_ITEM_RETURNED_BY_CUSTOMER) &&
                    stockItemEvent.getKey().equals(ItemEventKeyType.TICKET_ID);
            }).findFirst().map(StockItemEvent::getValue).orElse(null);
        }
        return Item.builder()
            .reference(reference)
            .itemNumber(stockItem.getItemNumber())
            .serialDetail(
                mapStockItemDetailsToSerialDetails(stockItem.getItemDetails())
            )
            .build();
    }

    List<SerialDetail> mapStockItemDetailsToSerialDetails(final List<StockItemDetail> stockItemDetails);

    default SerialDetail stockItemDetailToSerialDetail(final StockItemDetail stockItemDetail) {
        return SerialDetail.builder()
            .type(stockItemDetail.getDetail())
            .value(stockItemDetail.getValue())
            .build();
    }

    @Mapping(target = "callbackUrl", source = "request.callbackURL")
    @Mapping(target = "reference", source ="item.reference")
    ReturnItem mapItemToReturnItemPost(ReturnItemsRequest request, final Item item);
    @Mapping(target = "callbackUrl", source = "request.callbackURL")
    @Mapping(target = "reference", source ="item.reference")
    ReturnItem mapItemToReturnItem(ReturnItemsRequest request,  final Item item);

    RemoveItemsRequest toRemoveItemRequest(ReturnItemsRequest request);
}
