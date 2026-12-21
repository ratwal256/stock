package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.stock.StockItemEventResponse;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;


import java.util.Collection;
import java.util.List;

public interface StockItemEventRepository extends JpaRepository<StockItemEvent, Long> {
    List<StockItemEvent> getStockItemEventsByKeyInAndValueIn(List<ItemEventKeyType> secondaryKey, List<String> secondaryValue);

    List<StockItemEvent> findByIdIn(Collection<Long> id);

    @Query("""
        SELECT new dk.nuuday.smrbo.stock.model.stock.StockItemEventResponse(
                   e.id,
                   e.stockItem.id,
                   e.storeId,
                   e.event,
                   e.key,
                   e.value,
                   e.secondaryKey,
                   e.secondaryValue,
                   e.tertiaryKey,
                   e.tertiaryValue,
                   e.fromStatus,
                   e.toStatus,
                   e.createdBy,
                   e.createdAt,
                   e.updatedAt
        )
        FROM StockItemEvent e
        WHERE e.exportedTimeAtlas IS NULL
          AND e.id > :lastId
        ORDER BY e.id
        """)
    List<StockItemEventResponse> getUnexportedStockItemEventsForAtlas(@Param("lastId") Long lastId, Pageable pageable);

    @Modifying
    @Transactional
    @Query("UPDATE StockItemEvent e SET e.exportedTimeAtlas = :exportedTime WHERE e.id IN :ids")
    int markStockItemEventsAsExportedToAtlas(@Param("ids") Collection<Long> ids,
                                             @Param("exportedTime") LocalDateTime exportedTime);
}
