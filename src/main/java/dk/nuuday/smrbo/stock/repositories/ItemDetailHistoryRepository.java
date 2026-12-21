package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.ItemDetailHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ItemDetailHistoryRepository extends JpaRepository<ItemDetailHistory, Long> {
    Page<ItemDetailHistory> findAllByItemNumber(String itemNumber, PageRequest pageable);
}
