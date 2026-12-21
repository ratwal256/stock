package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.InventoryStatus;
import dk.nuuday.smrbo.stock.entities.InventoryStatusItem;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.inventory.InventoryCategoryStatusCount;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusItemDetails;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryStatusItemRepository extends JpaRepository<InventoryStatusItem, Long> {

    @Query(value = """
            SELECT i.category AS inventoryItemCategory,
                   SUM(i.quantity) AS expectedQuantity,
                   SUM(i.countedQuantity) AS countedQuantity,
                   SUM(i.adjustedQuantity) AS adjustedQuantity,
                   SUM(
                   CASE WHEN i.adjustmentStatus IS NOT NULL AND i.adjustmentStatus IN (:removeStatuses) THEN
                            CASE WHEN i.quantity - i.countedQuantity - i.adjustedQuantity >= 0 THEN i.quantity - i.countedQuantity - i.adjustedQuantity ELSE 0 END
                        WHEN i.adjustmentStatus IS NOT NULL AND i.adjustmentStatus NOT IN (:removeStatuses) THEN
                            CASE WHEN i.quantity - i.countedQuantity + i.adjustedQuantity >= 0 THEN i.quantity - i.countedQuantity + i.adjustedQuantity ELSE 0 END
                        ELSE
                            CASE WHEN i.quantity - i.countedQuantity >= 0 THEN i.quantity - i.countedQuantity ELSE 0 END
                        END
                   ) AS missingQuantity,
                   SUM(i.costDifference) AS costDifference
            FROM InventoryStatusItem i
            WHERE i.inventoryStatus.id=:inventoryStatusId
            GROUP BY i.category
            """)
    List<InventoryCategoryStatusCount> getInventoryCategoryStatusCount(@Param("inventoryStatusId") Long inventoryStatusId,
                                                                       @Param("removeStatuses") List<StatusType> removeStatuses);

    @Query(value = """
        SELECT COUNT(i)
        FROM InventoryStatusItem i
        WHERE i.inventoryStatus.id=:inventoryStatusId
        AND i.countedQuantity > i.quantity
        AND i.adjustedQuantity = 0
        """)
    Integer getItemCountWithUnexpectedQuantity(@Param("inventoryStatusId") final Long inventoryStatusId);

    Optional<InventoryStatusItem> findByInventoryStatusAndItemNumber(final InventoryStatus inventoryStatus, final String itemNumber);

    @Query("""
        SELECT i
        FROM InventoryStatusItem i
        WHERE i.inventoryStatus.id=:inventoryStatusId
        AND i.adjustedQuantity <> 0
    """)
    List<InventoryStatusItem> findAllAdjustedItems(@Param("inventoryStatusId") Long id);

    @Query("""
        SELECT i
        FROM InventoryStatusItem i
        WHERE i.inventoryStatus.id=:inventoryStatusId
        AND i.serialValueAdjusted = TRUE
    """)
    List<InventoryStatusItem> findAllSerialAdjustedItems(@Param("inventoryStatusId") Long id);

    void deleteInventoryStatusItemsByInventoryStatus(InventoryStatus inventoryStatus);

    @Query("""
        SELECT isi
        FROM InventoryStatusItem isi
        WHERE isi.inventoryStatus=:inventoryStatus
            AND isi.itemNumber=:itemNumber
            AND isi.serialValue=' '
            AND isi.adjustmentStatus IS NULL
    """)
    List<InventoryStatusItem> findAllInventoryStatusItemsForSerialMigration(@Param("inventoryStatus") InventoryStatus inventoryStatus, @Param("itemNumber") String itemNumber);
    Optional<InventoryStatusItem> findFirstByInventoryStatusAndItemNumberAndSerialValue(InventoryStatus inventoryStatus, String itemNumber, String value);

    Optional<InventoryStatusItem> findFirstByInventoryStatusAndSerialValue(InventoryStatus inventoryStatus, String value);

    @Query("""
         SELECT new dk.nuuday.smrbo.stock.model.inventory.InventoryStatusItemDetails(isi.id, isi.itemNumber, i.description, i.ean, isi.category, isi.quantity, isi.countedQuantity, isi.serialType,
                isi.serialValue, isi.updatedBy, isi.updatedAt, isi.adjustedQuantity, isi.costDifference, isi.adjustmentStatus)
         FROM InventoryStatusItem isi
         JOIN ItemDetail i
           ON isi.itemNumber = i.itemNumber
         WHERE isi.inventoryStatus.id=:inventoryStatusId
         AND (:itemStatus IS NULL OR ((:itemStatus = 'EXPECTED' AND isi.countedQuantity < isi.quantity AND (isi.adjustedQuantity = 0 OR isi.adjustedQuantity < isi.quantity - isi.countedQuantity))
                 OR (:itemStatus = 'COUNTED' AND isi.countedQuantity > 0)
                 OR (:itemStatus = 'ADJUSTED' AND isi.adjustedQuantity <> 0)
                 OR (:itemStatus = 'UNEXPECTED' AND isi.countedQuantity > isi.quantity AND isi.adjustedQuantity = 0)
            ))
           AND (:itemGroup IS NULL OR i.itemGroup=:itemGroup)
           AND (:updatedBy IS NULL OR isi.updatedBy=:updatedBy)
           AND (:inventoryStatusItemId IS NULL OR isi.id=:inventoryStatusItemId)
           AND (:searchInput IS NULL OR i.description iLIKE :searchInput OR i.itemNumber iLIKE :searchInput)
        """)
    Page<InventoryStatusItemDetails> getItems(@Param("inventoryStatusId") Long id,
                                              @Param("itemStatus") String itemStatus,
                                              @Param("updatedBy") String updatedBy,
                                              @Param("itemGroup") String itemGroup,
                                              @Param("searchInput") String searchInput,
                                              @Param("inventoryStatusItemId") Long inventoryStatusItemId,
                                              PageRequest pageRequest);

    @Query("""
         SELECT new dk.nuuday.smrbo.stock.model.inventory.InventoryStatusItemDetails(isi.id, isi.itemNumber, i.description, i.ean, isi.category, isi.quantity, isi.countedQuantity, isi.serialType,
                isi.serialValue, isi.updatedBy, isi.updatedAt, isi.adjustedQuantity, isi.costDifference, isi.adjustmentStatus)
         FROM InventoryStatusItem isi
         JOIN ItemDetail i
           ON isi.itemNumber = i.itemNumber
         WHERE isi.id=:inventoryStatusItemId
        """)
    InventoryStatusItemDetails getItem(@Param("inventoryStatusItemId") Long inventoryStatusItemId);
}
