package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.ItemGroup;
import dk.nuuday.smrbo.stock.model.inventory.ItemGroupSummary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ItemGroupRepository extends JpaRepository<ItemGroup, String> {
    @Query("""
            SELECT new dk.nuuday.smrbo.stock.model.inventory.ItemGroupSummary(ig.itemGroup, ig.description, COUNT(si.itemNumber))
            FROM ItemGroup ig
            LEFT OUTER JOIN ItemDetail id ON ig.itemGroup=id.itemGroup
            LEFT JOIN StockItem si ON si.itemNumber=id.itemNumber AND si.storeId=:storeId AND si.location!='REMOVED_FROM_STOCK' AND si.removed IS NULL
            WHERE ig.itemGroup IN (:itemGroup)
            GROUP BY ig.itemGroup, ig.description
            """)
    List<ItemGroupSummary> getItemGroupCount(@Param("storeId") Integer storeId, @Param("itemGroup") List<String> itemGroup);

    List<ItemGroup> findAllByOrderByDescriptionAsc();
}
