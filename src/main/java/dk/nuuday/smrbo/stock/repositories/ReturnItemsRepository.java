package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.Reservation;
import dk.nuuday.smrbo.stock.entities.ReturnItem;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ReturnItemsRepository extends JpaRepository<ReturnItem, String> {

    @Query("""
        SELECT ri
        FROM ReturnItem ri
        where ri.reference=:reference""")
    ReturnItem findByReference(@Param("reference") String reference);

    @Query("""
        SELECT ri
        FROM ReturnItem ri
        where ri.rootReference=:rootReference""")
    List<ReturnItem> findByRootReference(@Param("rootReference") String rootReference);
}
