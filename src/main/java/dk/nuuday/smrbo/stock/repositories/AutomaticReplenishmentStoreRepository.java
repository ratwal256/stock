package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.AutomaticReplenishmentStore;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentStoreId;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentStoreItem;
import dk.nuuday.smrbo.stock.model.replenisment.UsageCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AutomaticReplenishmentStoreRepository extends JpaRepository<AutomaticReplenishmentStore, AutomaticReplenishmentStoreId> {

    @Query("""
            SELECT ar.itemNumber AS itemNumber, ars.storeId AS storeId, ars.minimumStock AS minimumStock, ars.automaticAdjustment AS automaticAdjustment,
            ars.usageCategory AS usageCategory, ars.averageWeeklyUsage AS averageWeeklyUsage, ar.distributionKeyId AS distributionKeyId,
            ar.defaultMinimumStock AS defaultMinimumStock, ar.highUsageMinimumStock AS highUsageMinimumStock, ar.mediumUsageMinimumStock AS mediumUsageMinimumStock,
            ar.lowUsageMinimumStock AS lowUsageMinimumStock, ar.defaultAutomaticAdjustment AS defaultAutomaticAdjustment,
            ar.highUsageAutomaticAdjustment AS highUsageAutomaticAdjustment, ar.mediumUsageAutomaticAdjustment AS mediumUsageAutomaticAdjustment,
            ar.lowUsageAutomaticAdjustment AS lowUsageAutomaticAdjustment
            FROM AutomaticReplenishmentStore ars, AutomaticReplenishment ar
            WHERE ars.storeId = :storeId
            AND ars.automaticReplenishment.itemNumber = ar.itemNumber
        """)
    List<AutomaticReplenishmentStoreItem> findAllByStoreId(Integer storeId);

    @Query("""
            SELECT ar.itemNumber AS itemNumber, ars.storeId AS storeId, ars.minimumStock AS minimumStock, ars.automaticAdjustment AS automaticAdjustment,
            ars.usageCategory AS usageCategory, ars.averageWeeklyUsage AS averageWeeklyUsage, ar.distributionKeyId AS distributionKeyId,
            ar.defaultMinimumStock AS defaultMinimumStock, ar.highUsageMinimumStock AS highUsageMinimumStock, ar.mediumUsageMinimumStock AS mediumUsageMinimumStock,
            ar.lowUsageMinimumStock AS lowUsageMinimumStock, ar.defaultAutomaticAdjustment AS defaultAutomaticAdjustment,
            ar.highUsageAutomaticAdjustment AS highUsageAutomaticAdjustment, ar.mediumUsageAutomaticAdjustment AS mediumUsageAutomaticAdjustment,
            ar.lowUsageAutomaticAdjustment AS lowUsageAutomaticAdjustment
            FROM AutomaticReplenishmentStore ars, AutomaticReplenishment ar
            WHERE ars.storeId IN (:storeIds)
            AND ars.automaticReplenishment.itemNumber = ar.itemNumber
            AND ar.itemNumber IN (:itemNumbers)
        """)
    List<AutomaticReplenishmentStoreItem> findAllByStoreIdsAndItemNumbers(@Param("storeIds") List<Integer> storeId,
                                                                          @Param("itemNumbers") List<String> itemNumbers);

    @Modifying
    @Query("""
            UPDATE AutomaticReplenishmentStore ars SET ars.usageCategory = :usageCategory
            WHERE ars.automaticReplenishment.itemNumber = :itemNumber
                AND ars.storeId = :storeId
        """)
    void updateUsageCategory(String itemNumber, Integer storeId, UsageCategory usageCategory);

    @Modifying
    @Query("""
            UPDATE AutomaticReplenishmentStore ars SET ars.averageWeeklyUsage = :averageWeeklyUsage
            WHERE ars.automaticReplenishment.itemNumber = :itemNumber
                AND ars.storeId = :storeId
        """)
    void updateAverageWeeklyUsage(String itemNumber, Integer storeId, Integer averageWeeklyUsage);

    @Query("""
        SELECT ars FROM AutomaticReplenishmentStore ars
        WHERE ars.automaticReplenishment.itemNumber IN :itemNumbers
        """)
    List<AutomaticReplenishmentStore> getAllFromItemNumbers(@Param("itemNumbers") List<String> itemNumbers);
}
