package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.ItemGroup;
import dk.nuuday.smrbo.stock.entities.ItemGroupStoreUsageCategory;
import dk.nuuday.smrbo.stock.model.replenisment.ItemGroupStoreUsageCategoryId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ItemGroupStoreUsageCategoryRepository extends JpaRepository<ItemGroupStoreUsageCategory, ItemGroupStoreUsageCategoryId> {
    List<ItemGroupStoreUsageCategory> findAllByItemGroup(ItemGroup itemGroup);
}
