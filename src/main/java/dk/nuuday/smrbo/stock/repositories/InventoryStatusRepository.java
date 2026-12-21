package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.InventoryStatus;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.inventory.InventoryGroupExpectedCount;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusType;
import dk.nuuday.smrbo.stock.model.inventory.ItemNumberSummary;
import dk.nuuday.smrbo.stock.model.inventory.Status;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Repository
public interface InventoryStatusRepository extends JpaRepository<InventoryStatus, Long>, JpaSpecificationExecutor<InventoryStatus> {

    @Query("""
        SELECT new dk.nuuday.smrbo.stock.model.inventory.ItemNumberSummary(id.itemNumber, id.description, id.ean, ig.description, id.assortmentStatus, COUNT(si.itemNumber))
        FROM ItemDetail id
        JOIN ItemGroup ig ON id.itemGroup=ig.itemGroup
        LEFT OUTER JOIN StockItem si
          ON id.itemNumber=si.itemNumber AND si.storeId=:storeId AND si.status IN (:statusList) AND si.removed IS NULL
        WHERE id.itemNumber IN (:itemNumbers)
        GROUP BY id.itemNumber, id.description, id.ean, ig.description, id.assortmentStatus
        """)
    List<ItemNumberSummary> getItemNumberCount(@Param("itemNumbers") List<String> itemNumbers,
                                               @Param("storeId") Integer storeId,
                                               @Param("statusList") List<StatusType> statusList);

    default Page<InventoryStatus> getInventoryStatusHistory(@Param("storeId") Integer storeId,
                                                            @Param("status") Status status,
                                                            @Param("statusType") InventoryStatusType statusType,
                                                            @Param("fromDate") LocalDate fromDate,
                                                            @Param("toDate") LocalDate toDate,
                                                            PageRequest page) {
        return findAll(
            (inventoryStatus, query, criteriaBuilder) -> {

                List<Predicate> predicates = new ArrayList<>();
                if (storeId != null) {
                    predicates.add(criteriaBuilder.equal(inventoryStatus.get("storeId"), storeId));
                }

                if (status != null) {
                    predicates.add(criteriaBuilder.equal(inventoryStatus.get("status"), status));
                }

                if (statusType != null) {
                    predicates.add(criteriaBuilder.equal(inventoryStatus.get("statusType"), statusType));
                }

                if (fromDate != null) {
                    predicates.add(criteriaBuilder.greaterThanOrEqualTo(inventoryStatus.get("createdAt"), fromDate));
                }

                if (toDate != null) {
                    predicates.add(criteriaBuilder.lessThanOrEqualTo(inventoryStatus.get("createdAt"), toDate));
                }

                return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
            }
            , page);
    }

    @Query("""
        SELECT si.itemNumber as itemNumber, id.description as description, id.productType as productType, sid.detail as detail, sid.value as value, COUNT(*) as count
        FROM ItemDetail id, StockItem si
        LEFT JOIN StockItemDetail sid on si = sid.stockItem
        WHERE si.itemNumber = id.itemNumber
            AND id.itemGroup=:itemGroup
            AND si.storeId=:storeId
            AND si.status IN (:statusList)
            AND si.removed IS NULL
        GROUP BY si.itemNumber, id.description,id.productType, sid.detail, sid.value
    """)
    List<InventoryGroupExpectedCount> getExpectedCountsFromItemGroup(@Param("storeId") Integer storeId,
                                                                     @Param("itemGroup") String itemGroup,
                                                                     @Param("statusList") List<StatusType> statusList);

    @Query("""
        SELECT SUM(isi.countedQuantity)
        FROM InventoryStatusItem isi
        WHERE isi.inventoryStatus=:inventoryStatus
        """)
    Integer getTotalCountedQuantity(InventoryStatus inventoryStatus);

    @Query("""
        SELECT SUM(isi.costDifference)
        FROM InventoryStatusItem isi
        WHERE isi.inventoryStatus=:inventoryStatus
        """)
    BigDecimal getTotalCostDifference(InventoryStatus inventoryStatus);
}
