package dk.nuuday.smrbo.stock.helper;

import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.returns.Item;
import dk.nuuday.smrbo.stock.model.returns.ItemReturnEnums;
import dk.nuuday.smrbo.stock.model.returns.ReturnItemsRequest;

import java.util.List;

public class ReturnItemServiceMocks {

    public static ReturnItemsRequest.ReturnItemsRequestBuilder createReturnItemsRequest() {
        return ReturnItemsRequest.builder()
            .storeId(7878)
            .returnType(ItemReturnEnums.ReturnType.STORE_RETURN)
            .equipmentType(ItemReturnEnums.ReturnEquipmentType.OWNED)
            .returnStatus(ItemReturnEnums.ReturnStatus.ACCEPTED_IN_STOCK)
            .returnReason(ItemReturnEnums.ReturnReason.UPGRADE)
            .reference("bfa63a1d-e492-4d0b-990a-0aa18eb547c2");
    }

    public static Item.ItemBuilder createItem(final String itemNumber) {
        return Item.builder()
            .itemNumber(itemNumber)
            .serialDetail(List.of(SerialDetail.builder()
            .type(ItemDetailType.IMEI)
            .value("352986116114619")
            .build()));
    }
}
