package dk.nuuday.smrbo.stock.mappers;

import dk.nuuday.smrbo.stock.entities.Reservation;
import dk.nuuday.smrbo.stock.entities.ReservationItem;
import dk.nuuday.smrbo.stock.model.item.ItemReference;
import dk.nuuday.smrbo.stock.model.item.ItemReservationStatus;
import dk.nuuday.smrbo.stock.model.reservation.ReservationStatus;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ReservationMapper {
    @Mapping(target = "items", source = "reservationItems")
    @Mapping(target = "rootReference", source = "reference")
    ReservationStatus reservationToReservationStatus(Reservation reservation);

    ItemReservationStatus reservationItemToReservationItemStatus(ReservationItem reservationItem);

    List<ItemReference> reservationItemsToItemReferences(List<ReservationItem> items);
    ItemReference reservationItemToItemReference(ReservationItem item);
}
