package dk.nuuday.smrbo.stock.mappers;

import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface VisitationItemMapper {

    List<SerialDetail> mapStockItemDetailsToSerialDetails(final List<StockItemDetail> stockItemDetails);

    default SerialDetail stockItemDetailToSerialDetail(final StockItemDetail stockItemDetail) {
        return SerialDetail.builder()
            .type(stockItemDetail.getDetail())
            .value(stockItemDetail.getValue())
            .build();
    }
}
