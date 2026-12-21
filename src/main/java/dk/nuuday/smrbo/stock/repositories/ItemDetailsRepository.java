package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.InventoryItem;
import dk.nuuday.smrbo.stock.model.stock.ItemDetailResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ItemDetailsRepository extends JpaRepository<ItemDetail, String> {

    @Query(value = """
        SELECT i AS itemDetails, COUNT (si) AS inStock
        FROM ItemDetail i
        JOIN StockItem si
          ON i.itemNumber = si.itemNumber
            AND (si.removed IS NULL OR si.status IN (:removeStatues))
            AND (:storeId IS NULL OR si.storeId=:storeId)
          WHERE (:status IS NULL OR si.status=:status)
            AND (:itemGroups IS NULL OR i.itemGroup =:itemGroups)
            AND (:assortmentStatuses IS NULL OR i.assortmentStatus =:assortmentStatuses)
            AND (:searchTerm IS NULL OR (i.description iLIKE :searchTerm OR i.itemNumber LIKE :searchTerm OR i.ean LIKE :searchTerm))
        GROUP BY i
        """)
    Page<InventoryItem> getStoreInventoryList(@Param("storeId") Integer storeId,
                                              @Param("status") StatusType status,
                                              @Param("itemGroups") String itemGroups,
                                              @Param("assortmentStatuses") AssortmentStatus assortmentStatuses,
                                              @Param("searchTerm") String searchTerm,
                                              @Param("removeStatues") List<StatusType> removeStatuses,
                                              Pageable pageable);

    @Query("""
        SELECT i AS itemDetails, COUNT(si.id) AS inStock
        FROM ItemDetail i
        LEFT OUTER JOIN StockItem si
          ON i.itemNumber = si.itemNumber
            AND si.removed IS NULL
            AND si.storeId=:storeId
          WHERE (:itemGroup IS NULL OR i.itemGroup =:itemGroup)
            AND (:assortmentStatuses IS NULL OR i.assortmentStatus IN :assortmentStatuses)
            AND (:searchTerm IS NULL OR (i.description iLIKE :searchTerm OR i.itemNumber LIKE :searchTerm OR i.ean iLIKE :searchTerm))
        GROUP BY i.itemNumber
        """)
    Page<InventoryItem> findItemAssortmentDetails(@Param("storeId") final Integer storeId,
                                                  @Param("itemGroup") final String itemGroup,
                                                  @Param("assortmentStatuses") List<AssortmentStatus> assortmentStatuses,
                                                  @Param("searchTerm") final String searchTerm,
                                                  final Pageable pageable);

    Optional<ItemDetail> findFirstByItemNumber(String itemNumber);

    List<ItemDetail> findAllByItemGroup(String itemGroup);

    @Modifying
    @Query("""
    UPDATE ItemDetail i
    SET i.backOrderReserveCount =
        CASE
            WHEN i.backOrderReserveCount IS NULL OR i.backOrderReserveCount + :quantity < 0
                THEN GREATEST(:quantity, 0)
            ELSE i.backOrderReserveCount + :quantity
        END
    WHERE i.itemNumber = :itemNumber
""")
    void increaseBackOrderCount(
        @Param("itemNumber") String itemNumber,
        @Param("quantity") Integer quantity
    );

    @Query("""
        SELECT new dk.nuuday.smrbo.stock.model.stock.ItemDetailResponse(
                   d.itemNumber, d.itemGroup, d.imageUrl, d.description, d.manufacturer,
                   d.ean, d.ean2, d.itemGroupDescription, d.productType,
                   d.assortmentStatus, d.itemSerialType, d.estimatedDeliveryDate,
                   d.automaticReplenishment, d.backOrderAllow, d.manualReplenishmentAllowed,
                   d.costPrice, d.replacesItemNumber, d.replacedByItemNumber, d.itemReturnTo,
                   d.backOrderAlwaysAllow, d.backOrderMaxCount, d.backOrderReserveCount,
                   d.backOrderFromDate, d.backOrderToDate, d.comment, d.preBackOrderDeliveryOption,
                   d.createdAt, d.lastModifiedAt)
        FROM ItemDetail d
        ORDER BY d.itemNumber
        """)
    List<ItemDetailResponse> getItemDetailsForAtlas();

    @Query("""
     SELECT i.ean FROM ItemDetail i WHERE i.itemNumber = :itemNumber""")
    String findEanByItemNumber(@Param("itemNumber") String itemNumber);
}
