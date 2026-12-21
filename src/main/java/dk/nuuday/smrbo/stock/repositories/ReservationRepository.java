package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.Reservation;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Query("""
        SELECT r
        FROM Reservation r
        where r.reference=:reference""")
    Reservation findByReference(@NotNull @Param("reference") String reference);

    @Query("""
        SELECT r
        FROM Reservation r
        LEFT JOIN r.reservationItems ri
        GROUP BY r
        HAVING COUNT (ri) = 0""")
    List<Reservation> findAllOrphanReservations();
}
