package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.stock.StockItemDetailResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface StockItemDetailRepository extends JpaRepository<StockItemDetail, Long> {
    List<StockItemDetail> getStockItemDetailsByDetailInAndValueIn(final List<ItemDetailType> detail, final List<String> value);

    List<StockItemDetail> getStockItemDetailsByValueIn(final List<String> value);

    @Query("""
        SELECT new dk.nuuday.smrbo.stock.model.stock.StockItemDetailResponse(
                   sid.id,
                   sid.stockItem.id,
                   sid.detail,
                   sid.value,
                   sid.createdAt,
                   sid.updatedAt
        )
        FROM StockItemDetail sid
        ORDER BY sid.id
        """)
    List<StockItemDetailResponse> getStockItemDetailsForAtlas();

    @Query("""
            SELECT sid
            FROM StockItemDetail sid, StockItem  si
            WHERE si.itemNumber = :itemNumber
            AND si.id = sid.stockItem.id
            AND si.storeId = :storeId
            AND sid.value = :value
            AND si.removed IS NULL
    """)
    List<StockItemDetail> findStockItemDetailsByItemAndValue(Integer storeId, String itemNumber, String value);
}
