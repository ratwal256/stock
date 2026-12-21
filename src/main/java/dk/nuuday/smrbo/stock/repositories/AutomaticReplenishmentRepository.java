package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.AutomaticReplenishment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AutomaticReplenishmentRepository extends JpaRepository<AutomaticReplenishment, String> {

}
