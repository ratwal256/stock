package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.model.IrisReportImeiNumbers;
import dk.nuuday.smrbo.stock.model.IrisReportStockLevels;
import dk.nuuday.smrbo.stock.model.IrisReportStockMovements;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.stock.ItemDetailResponse;
import dk.nuuday.smrbo.stock.model.stock.StockItemData;
import dk.nuuday.smrbo.stock.model.stock.StockItemResponse;
import dk.nuuday.smrbo.stock.model.stock.StoreItemOverview;
import dk.nuuday.smrbo.stock.model.stock.StoreItemSupply;
import dk.nuuday.smrbo.stock.model.stock.StoreItemSupplyByStatus;
import dk.nuuday.smrbo.stock.model.stock.StoreItemUsage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface StockItemRepository extends JpaRepository<StockItem, Long> {
    @Query("""
        SELECT COUNT(si)
        FROM StockItem si, ItemDetail id
        WHERE si.storeId=:store
            AND si.itemNumber=:itemNumber
            AND si.itemNumber=id.itemNumber
            AND id.assortmentStatus IN ('ASSORTMENT', 'END_OF_SALES', 'RETURN')
            AND si.location IN ('IN_STORE', 'BACK_ROOM')
            AND si.status = 'SELLABLE'
            AND si.removed IS NULL""")
    Integer countStoreSupply(@Param("store") final int storeId, @Param("itemNumber") final String itemNumber);

    @Query("""
        SELECT COUNT(si)
        FROM StockItem si, ItemDetail id
        WHERE si.storeId=:store
            AND si.itemNumber=:itemNumber
            AND si.itemNumber=id.itemNumber
            AND id.assortmentStatus IN ('ASSORTMENT', 'END_OF_SALES', 'RETURN')
            AND si.location IN ('IN_STORE', 'BACK_ROOM')
            AND si.status ='IMPERFECT'
            AND si.removed IS NULL""")
    Integer countStoreSupplyOutlet(@Param("store") final int storeId, @Param("itemNumber") final String itemNumber);

    @Query("""
        SELECT si.itemNumber AS itemNumber, COUNT(si) AS supplyCount
        FROM StockItem si, ItemDetail id
        WHERE si.storeId=:store
            AND si.itemNumber IN :itemNumberList
            AND si.itemNumber=id.itemNumber
            AND si.location IN ('IN_STORE', 'BACK_ROOM')
            AND si.status = 'SELLABLE'
            AND si.removed IS NULL
            AND id.assortmentStatus IN ('ASSORTMENT', 'END_OF_SALES', 'RETURN')
        GROUP BY si.itemNumber""")
    List<StoreItemSupply> countStoreSupply(@Param("store") final int storeId, @Param("itemNumberList") final List<String> itemNumberList);

    @Query("""
        SELECT si.itemNumber AS itemNumber, COUNT(si) AS supplyCount
        FROM StockItem si, ItemDetail id
        WHERE si.storeId=:store
            AND si.itemNumber IN :itemNumberList
            AND si.itemNumber=id.itemNumber
            AND si.location IN ('IN_STORE', 'BACK_ROOM')
            AND si.status = 'IMPERFECT'
            AND si.removed IS NULL
            AND id.assortmentStatus IN ('ASSORTMENT', 'END_OF_SALES', 'RETURN')
        GROUP BY si.itemNumber""")
    List<StoreItemSupply> countStoreSupplyOutlet(@Param("store") final int storeId, @Param("itemNumberList") final List<String> itemNumberList);

    @Query("""
        SELECT si.itemNumber AS itemNumber, COUNT(si) AS supplyCount
        FROM StockItem si
        WHERE si.storeId=:store
            AND si.itemNumber IN :itemNumberList
            AND si.location IN ('IN_STORE', 'BACK_ROOM')
            AND si.status = 'SELLABLE'
            AND si.removed IS NULL
        GROUP BY si.itemNumber""")
    List<StoreItemSupply> countStoreInventory(@Param("store") final int storeId, @Param("itemNumberList") final List<String> itemNumberList);

    @Query("""
        SELECT si.itemNumber AS itemNumber, COUNT(si) AS supplyCount
        FROM StockItem si
        WHERE si.storeId=:store
            AND si.itemNumber IN :itemNumberList
            AND si.location='IN_STORE'
            AND si.removed IS NULL
            AND si.status=:status
        GROUP BY si.itemNumber""")
    List<StoreItemSupply> countStoreSupply(@Param("store") final int storeId,
                                           @Param("status") final StatusType status,
                                           @Param("itemNumberList") final List<String> itemNumberList);

    @Query("""
        SELECT si.storeId as storeId, si.itemNumber AS itemNumber, COUNT(si) AS supplyCount
        FROM StockItem si, ItemDetail id
        WHERE si.itemNumber IN :itemNumberList

            AND si.removed IS NULL
            AND si.itemNumber=id.itemNumber
            AND si.location IN ('IN_STORE', 'BACK_ROOM')
            AND si.status = 'SELLABLE'
            AND id.assortmentStatus IN ('ASSORTMENT', 'END_OF_SALES', 'RETURN')
        GROUP BY si.storeId, si.itemNumber""")
    List<StoreItemSupply> countStoreSupply(@Param("itemNumberList") final List<String> itemNumberList);

    @Query("""
        SELECT si.storeId as storeId, si.itemNumber AS itemNumber, COUNT(si) AS supplyCount
        FROM StockItem si, ItemDetail id
        WHERE si.itemNumber IN :itemNumberList

            AND si.removed IS NULL
            AND si.itemNumber=id.itemNumber
            AND si.location IN ('IN_STORE', 'BACK_ROOM')
            AND si.status = 'IMPERFECT'
            AND id.assortmentStatus IN ('ASSORTMENT', 'END_OF_SALES', 'RETURN')
        GROUP BY si.storeId, si.itemNumber""")
    List<StoreItemSupply> countStoreSupplyForOutlet(@Param("itemNumberList") final List<String> itemNumberList);

    @Query("""
        SELECT si.status AS status, COUNT(si) AS supplyCount
        FROM StockItem si
        WHERE si.storeId=:store
            AND si.itemNumber = :itemNumber
            AND (si.removed IS NULL OR si.status='SENT_TO_REPAIR_CENTER')
        GROUP BY si.status""")
    List<StoreItemSupplyByStatus> countItemByStatus(@Param("store") final Integer storeId, @Param("itemNumber") final String itemNumber);

    @Query("""
        SELECT si
        FROM StockItem si
        WHERE si.itemNumber IN :itemNumber
            AND si.removed IS NULL""")
    List<StockItem> findAllByItemItemNumberIn(@Param("itemNumber") List<String> itemNumber);

    @Query("""
        SELECT si
        FROM StockItem si
        WHERE si.itemNumber IN :itemNumber
            AND si.storeId=:storeId
            AND si.status='SELLABLE'
            AND si.removed IS NULL""")
    List<StockItem> findAllByStoreIdItemItemNumberIn(@Param("storeId") Integer storeId, @Param("itemNumber") List<String> itemNumber);

    @Query("""
        SELECT si
        FROM StockItem si
        WHERE si.itemNumber IN :itemNumber
            AND si.storeId=:storeId
            AND si.removed IS NULL""")
    List<StockItem> findAllByStoreIdAndItemNumberIn(@Param("storeId") final Integer storeId, @Param("itemNumber") final List<String> itemNumber);

    @Query("""
        SELECT si FROM StockItem si
        LEFT JOIN StockItemEvent e ON si.id = e.stockItem.id
            AND e.id = (SELECT MAX(e2.id) FROM StockItemEvent e2 WHERE e2.stockItem.id = si.id)
            AND e.event='ITEM_MOVED_TO_VISITATION'
        WHERE si.status ='VISITATION'
        AND (:storeId IS NULL OR si.storeId=:storeId)
        AND (:key IS NULL OR e.key=:key)
        AND (:value IS NULL OR e.value=:value)
        AND si.removed IS NULL
        AND (:searchTerm IS NULL
             OR (si.itemNumber iLIKE :searchTerm )
             OR si IN (SELECT sid.stockItem from StockItemDetail sid
                         where sid.value ilike :searchTerm)
             OR si.itemNumber IN(SELECT id.itemNumber FROM ItemDetail id
                          where id.ean ilike :searchTerm)
             OR si.itemNumber IN(SELECT id.itemNumber FROM ItemDetail id
                          where id.description ilike :searchTerm)
                         )
        ORDER BY si.createdAt""")
    Page<StockItem> getVisitationItemEvents(@Param("storeId") final Integer storeId,
                                            @Param("key") final ItemEventKeyType eventKey,
                                            @Param("value") final String value,
                                            @Param("searchTerm") final String searchTerm,
                                            final Pageable pageable);

    @Query("""
        SELECT si
        FROM StockItem si
        WHERE si.itemNumber IN :itemNumber
            AND (:storeId IS NULL OR si.storeId=:storeId)
            AND (:status IS NULL OR si.status=:status)
            AND (si.removed IS NULL OR si.status='SENT_TO_REPAIR_CENTER')
            ORDER BY si.createdAt""")
    List<StockItem> findAllByStoreIdAndItemNumberIn(@Param("storeId") final Integer storeId, @Param("itemNumber") final List<String> itemNumber, @Param("status") final StatusType status);

    @Query("""
        SELECT si
        FROM StockItem si
        WHERE si.storeId=:storeId
            AND si.status=:status
            AND si.removed IS NULL""")
    Page<StockItem> findAllByStoreIdAndStatus(@Param("storeId") Integer storeId, @Param("status") StatusType status, Pageable pageable);

    @Query("""
        SELECT si.id AS stockItemId, si.itemNumber AS itemNumber, si.storeId AS storeId, si.location AS location, si.status AS status, sid.detail AS serialType, sid.value AS serialValue
        FROM StockItem si
        LEFT JOIN StockItemDetail sid
            ON si.id = sid.stockItem.id
        WHERE si.itemNumber IN :itemNumber
            AND (:storeId IS NULL OR si.storeId=:storeId)
            AND (:status IS NULL OR si.status=:status)
            AND (si.removed IS NULL OR si.status IN (:removeStatuses))
            ORDER BY si.itemNumber, si.createdAt""")
    List<StoreItemOverview> getStoreItemOverview(@Param("storeId") Integer storeId,
                                                 @Param("itemNumber") List<String> itemNumber,
                                                 @Param("status") StatusType status,
                                                 @Param("removeStatuses") List<StatusType> removeStatuses);

    List<StockItem> findAllByStoreIdAndItemNumber(final Integer storeId, final String itemNumber);

    List<StockItem> findAllByStoreIdAndItemNumberAndStatus(final Integer storeId, final String itemNumber, final StatusType status);

    @Query("""
            SELECT AVG(si.costPrice)
            FROM StockItem si
            WHERE si.itemNumber=:itemNumber
                AND (:storeId IS NULL OR si.storeId=:storeId)
                AND si.removed IS NULL
                AND si.status IN (:statusList)
        """)
    BigDecimal getAverageCostPrice(@Param("itemNumber") String itemNumber,
                                   @Param("storeId") Integer storeId,
                                   @Param("statusList") List<StatusType> statusList);

    @Query("""
            SELECT COUNT(si)
            FROM StockItem si
            WHERE si.itemNumber=:itemNumber
                AND (:storeId IS NULL OR si.storeId=:storeId)
                AND si.removed IS NULL
                AND si.status IN (:statusList)
        """)
    Integer getInventoryCountForByStatusList(@Param("itemNumber") String itemNumber,
                                             @Param("storeId") Integer storeId,
                                             @Param("statusList") List<StatusType> statusList);

    @Query("""
        SELECT si.itemNumber AS itemNumber, si.storeId AS storeId, COUNT(*) AS usage
        FROM StockItemEvent sie, StockItem si
        WHERE sie.createdAt >= :fromDate
            AND sie.stockItem=si
            AND sie.event='ITEM_COLLECTED_IN_STORE'
            AND si.status='HANDED_TO_CUSTOMER'
        GROUP BY si.itemNumber, si.storeId
        """)
    List<StoreItemUsage> getStockItemUsage(@Param("fromDate") LocalDateTime fromDate);

    @Modifying
    @Query("""
            UPDATE StockItem si SET si.currentValue=:averageCostPrice
            WHERE si.itemNumber=:itemNumber
                AND si.storeId=:storeId
                AND si.removed IS NULL
                AND si.status IN (:statusList)
        """)
    void setCurrentValue(@Param("itemNumber") String itemNumber,
                         @Param("storeId") Integer storeId,
                         @Param("averageCostPrice") BigDecimal averageCostPrice,
                         @Param("statusList") List<StatusType> statusList);
    @Modifying
    @Query("""
            UPDATE StockItem si SET si.financialCurrentValue=:averageCostPrice
            WHERE si.itemNumber=:itemNumber
                AND si.storeId=:storeId
                AND si.removed IS NULL
                AND si.status IN (:statusList)
        """)
    void setFinancialCurrentValue(@Param("itemNumber") String itemNumber,
                         @Param("storeId") Integer storeId,
                         @Param("averageCostPrice") BigDecimal averageCostPrice,
                         @Param("statusList") List<StatusType> statusList);

    @Query("""
        SELECT si
         FROM StockItem si
         JOIN StockItemDetail sid
           ON si.id = sid.stockItem.id
         WHERE si.itemNumber=:itemNumber
             AND si.storeId=:storeId
             AND si.removed IS NULL
             AND sid.value=:value
         """)
    List<StockItem> getStockItemByItemNumberAndStoreIdAndDetailValue(@Param("itemNumber") String itemNumber,
                                                                     @Param("storeId") Integer storeId,
                                                                     @Param("value") String value);

    @Query("""
        SELECT si
         FROM StockItem si
         LEFT JOIN StockItemDetail sid
           ON si.id = sid.stockItem.id
         WHERE si.itemNumber=:itemNumber
             AND si.storeId=:storeId
             AND si.removed IS NULL
             AND sid.value IS NULL
         """)
    List<StockItem> getStockItemByItemNumberAndStoreIdAndNoItemDetails(@Param("itemNumber") String itemNumber,
                                                                       @Param("storeId") Integer storeId);

    @Query(value = """
        SELECT
            si.store_id AS storeId,
            si.item_number AS itemNumber,
            COUNT(*) AS amountSold,
            si.updated_at AS salesDate
        FROM
            stock_items si
        WHERE
            si.status IN :soldRentedReplacedStatusTypes
            AND si.updated_at BETWEEN :fromDate AND :toDate
        GROUP BY
            si.store_id,
            si.item_number,
            si.updated_at
        """, nativeQuery = true)
    List<IrisReportStockMovements> getIrisReportStockMovements(
        @Param("fromDate") LocalDateTime fromDate,
        @Param("toDate") LocalDateTime toDate,
        @Param("soldRentedReplacedStatusTypes") List<String> soldRentedReplacedStatusTypes);

    @Query(value = """
        SELECT
            si.store_id AS storeId,
            si.item_number AS itemNumber,
            COUNT(*) AS amountInStock,
            CURRENT_DATE AS reportDate
        FROM
            stock_items si
        WHERE si.status IN :inStockStatusTypes
        AND (si.status != 'VISITATION' OR si.removed IS NULL)
        GROUP BY
            si.store_id,
            si.item_number
        """, nativeQuery = true)
    List<IrisReportStockLevels> getIrisReportStockLevels(
        @Param("inStockStatusTypes") List<String> inStockStatusTypes);

    @Query(value = """
        SELECT
            si.store_id AS storeId,
            si.item_number AS itemNumber,
            sid.value AS imeiNumber,
            si.updated_at AS salesDate
        FROM
            stock_items si
        LEFT JOIN
            stock_item_details sid ON si.id = sid.stock_item_id
        WHERE
            si.status IN :soldRentedReplacedStatusTypes
            AND si.updated_at BETWEEN :fromDate AND :toDate
            AND sid.detail IN :imeiDetailTypes
        GROUP BY
            si.store_id,
            si.item_number,
            si.updated_at,
            sid.value
        """, nativeQuery = true)
    List<IrisReportImeiNumbers> getIrisReportImeiNumbers(
        @Param("fromDate") LocalDateTime fromDate,
        @Param("toDate") LocalDateTime toDate,
        @Param("soldRentedReplacedStatusTypes") List<String> soldRentedReplacedStatusTypes,
        @Param("imeiDetailTypes") List<String> imeiDetailTypes);


    @Query("""
        SELECT new dk.nuuday.smrbo.stock.model.stock.StockItemData(si.id, si.itemNumber, si.storeId, si.status, si.location,
        si.added, si.removed, si.costPrice, si.currentValue, id.assortmentStatus, e.event, e.value, sid.detail, sid.value,id.description, id.itemGroup)
        FROM ItemDetail id, StockItem si
        LEFT JOIN StockItemDetail sid ON si.id = sid.stockItem.id
        LEFT JOIN StockItemEvent e ON si.id = e.stockItem.id
            AND e.id = (SELECT MAX(e2.id) FROM StockItemEvent e2 WHERE e2.stockItem.id = si.id)
        WHERE si.itemNumber=id.itemNumber
            AND (si.storeId=:storeId OR :storeId IS NULL)
        """)
    Page<StockItemData> getStockDataItems(@Param("storeId") Integer storeId, final Pageable pageable);

    @Query("""
        SELECT new dk.nuuday.smrbo.stock.model.stock.StockItemResponse(
                   si.id,
                   si.itemNumber,
                   si.storeId,
                   si.location,
                   si.status,
                   si.added,
                   si.removed,
                   si.costPrice,
                   si.currentValue,
                   si.createdAt,
                   si.updatedAt,
                   si.financialCurrentValue,
                   si.shipmentReference
        )
        FROM StockItem si
        WHERE si.id > :lastId
        ORDER BY si.id
        """)
    List<StockItemResponse> getStockItemsForAtlas(@Param("lastId") Long lastId, Pageable pageable);

}
