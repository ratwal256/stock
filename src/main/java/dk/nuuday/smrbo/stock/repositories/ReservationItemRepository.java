package dk.nuuday.smrbo.stock.repositories;

import dk.nuuday.smrbo.stock.entities.ReservationItem;
import dk.nuuday.smrbo.stock.model.item.ItemReservations;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReservationItemRepository extends JpaRepository<ReservationItem, Long> {

    @Query("""
        SELECT ri
        FROM ReservationItem ri
        where ri.reference=:reference""")
    ReservationItem findByReference(@NotNull @Param("reference") String reference);

    @Query("""
        SELECT SUM(ri.quantity)
        FROM ReservationItem ri
        WHERE ri.warehouseId=:warehouse
            AND ri.itemNumber=:itemNumber
            AND (ri.expireTime is null OR ri.expireTime >= CURRENT_TIMESTAMP)""")
    Optional<Integer> countWarehouseReservations(@Param("warehouse") final int warehouseId, @Param("itemNumber") final String itemNumber);

    @Query("""
        SELECT ri.itemNumber AS itemNumber, SUM(ri.quantity) AS reservations
        FROM ReservationItem ri
        WHERE ri.warehouseId=:warehouse
            AND ri.itemNumber IN :itemNumberList
            AND (ri.expireTime is null OR ri.expireTime >= CURRENT_TIMESTAMP)
        GROUP BY ri.itemNumber""")
    List<ItemReservations> countWarehouseReservations(@Param("warehouse") final int warehouseId, @Param("itemNumberList") final List<String> itemNumberList);

    @Query("""
        SELECT ri
        FROM ReservationItem ri
        WHERE ri.reservationType = 'SOFT'
            AND ri.expireTime is not null
            AND ri.expireTime < CURRENT_TIMESTAMP""")
    List<ReservationItem> findAllExpiredSoftReservations();

    @Query("""
        SELECT SUM(ri.quantity)
        FROM ReservationItem ri
        WHERE ri.storeId=:store
            AND ri.itemNumber=:itemNumber
            AND ri.outletSale is null
            AND (ri.expireTime is null OR ri.expireTime >= CURRENT_TIMESTAMP)""")
    Optional<Integer> countStoreReservations(@Param("store") final Integer storeId, @Param("itemNumber") final String itemNumber);
    @Query("""
        SELECT SUM(ri.quantity)
        FROM ReservationItem ri
        WHERE ri.storeId=:store
            AND ri.itemNumber=:itemNumber
            AND ri.outletSale='Y'
            AND (ri.expireTime is null OR ri.expireTime >= CURRENT_TIMESTAMP)""")
    Optional<Integer> countStoreReservationsOutlet(@Param("store") final Integer storeId, @Param("itemNumber") final String itemNumber);


    @Query("""
        SELECT ri.storeId AS storeId, ri.itemNumber as itemNumber, SUM(ri.quantity) AS reservations
        FROM ReservationItem ri
        WHERE ri.storeId=:store
            AND ri.itemNumber IN :itemNumberList
            AND (ri.expireTime is null OR ri.expireTime >= CURRENT_TIMESTAMP)
            AND ri.outletSale is null
        GROUP BY ri.storeId, ri.itemNumber""")
    List<ItemReservations> countStoreReservations(@Param("store") final Integer storeId, @Param("itemNumberList") final List<String> itemNumberList);
    @Query("""
        SELECT ri.storeId AS storeId, ri.itemNumber as itemNumber, SUM(ri.quantity) AS reservations
        FROM ReservationItem ri
        WHERE ri.storeId=:store
            AND ri.itemNumber IN :itemNumberList
            AND ri.outletSale='Y'
            AND (ri.expireTime is null OR ri.expireTime >= CURRENT_TIMESTAMP)
        GROUP BY ri.storeId, ri.itemNumber""")
    List<ItemReservations> countStoreReservationsOutlet(@Param("store") final Integer storeId, @Param("itemNumberList") final List<String> itemNumberList);


    @Query("""
        SELECT ri.storeId AS storeId, ri.itemNumber as itemNumber, SUM(ri.quantity) AS reservations
        FROM ReservationItem ri
        WHERE ri.itemNumber IN :itemNumberList
            AND (ri.expireTime is null OR ri.expireTime >= CURRENT_TIMESTAMP)
            AND ri.outletSale is null
        GROUP BY ri.storeId, ri.itemNumber""")
    List<ItemReservations> countStoreReservations(@Param("itemNumberList") final List<String> itemNumberList);
    @Query("""
        SELECT ri.storeId AS storeId, ri.itemNumber as itemNumber, SUM(ri.quantity) AS reservations
        FROM ReservationItem ri
        WHERE ri.itemNumber IN :itemNumberList
            AND (ri.expireTime is null OR ri.expireTime >= CURRENT_TIMESTAMP)
            AND ri.outletSale='Y'
        GROUP BY ri.storeId, ri.itemNumber""")
    List<ItemReservations> countStoreReservationsOutlet(@Param("itemNumberList") final List<String> itemNumberList);
}
