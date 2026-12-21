package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.StoreItemValue;
import dk.nuuday.smrbo.stock.model.item.StoreItemValueId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;

@Repository
public interface StoreItemValueRepository extends JpaRepository<StoreItemValue, StoreItemValueId> {

    Optional<StoreItemValue> findByItemNumberAndStoreId(String itemNumber, Integer storeId);

    @Query("""
            SELECT AVG(siv.averageCostPrice)
            FROM StoreItemValue siv
            WHERE siv.itemNumber=:itemNumber
        """)
    Optional<BigDecimal> findAverageValue(String itemNumber);
}
