package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.model.stock.StockOverviewRow;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.stereotype.Repository;

import java.util.stream.Stream;

@Repository
public interface StockReportRepository extends JpaRepository<StockItem, Long> {

    @Query(value = """
        SELECT
            si.id                     AS id,
            si.item_number            AS itemNumber,
            id.description            AS description,
            id.item_group             AS itemGroup,
            id.item_group_description AS itemGroupDescription,
            id.assortment_status      AS assortmentStatus,
            si.current_value          AS currentValue,
            si.location               AS location,
            si.status                 AS status,
            si.store_id               AS storeId,
            id.ean                    AS eanValue
        FROM stock_items si
        JOIN item_details id
            ON si.item_number = id.item_number
        WHERE si.removed IS NULL
        """, nativeQuery = true)
    @QueryHints({
        @QueryHint(name = "org.hibernate.fetchSize", value = "1000")
    })
    Stream<StockOverviewRow> streamStockOverviewRows();
}
