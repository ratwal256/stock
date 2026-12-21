package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.EanOverride;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EanOverrideRepository extends JpaRepository<EanOverride, String> {

    Optional<EanOverride> findByEan(String ean);

    List<EanOverride> findAllByItemNumber(String itemNumber);
}
