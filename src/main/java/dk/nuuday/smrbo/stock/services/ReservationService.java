package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.InputErrorException;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.Reservation;
import dk.nuuday.smrbo.stock.entities.ReservationItem;
import dk.nuuday.smrbo.stock.mappers.ReservationMapper;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemReference;
import dk.nuuday.smrbo.stock.model.item.ItemReservation;
import dk.nuuday.smrbo.stock.model.reservation.CancelReservationResponse;
import dk.nuuday.smrbo.stock.model.reservation.CreateHardReservationRequest;
import dk.nuuday.smrbo.stock.model.reservation.CreateSoftReservationRequest;
import dk.nuuday.smrbo.stock.model.reservation.RefreshSoftReservationRequest;
import dk.nuuday.smrbo.stock.model.reservation.ReservationStatus;
import dk.nuuday.smrbo.stock.model.reservation.ReservationType;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.ReservationItemRepository;
import dk.nuuday.smrbo.stock.repositories.ReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ObjectUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class ReservationService {
    private final ReservationRepository reservationRepository;
    private final ReservationItemRepository reservationItemRepository;
    private final ReservationMapper reservationMapper;
    private final StockAvailabilityService stockAvailabilityService;
    private final StockItemService stockItemService;
    private final ItemDetailsRepository itemDetailsRepository;

    @Transactional
    public ReservationStatus createSoftReservation(final CreateSoftReservationRequest request) throws InputErrorException {

        log.info(">>> createSoftReservation {}", request);

        final List<ItemReservation> items = request.getItems();
        validateSerialDetails(items);
        validateWarehouseAvailability(items);
        validateStoreAvailability(items);

        var reservation = reservationRepository.findByReference(request.getRootReference());
        if (reservation == null) {
            reservation = Reservation.builder()
                .reference(request.getRootReference())
                .quoteNumber(request.getQuoteNumber())
                .build();
        } else {
            reservation.setUpdatedAt(LocalDateTime.now());
        }

        final var expireTime = LocalDateTime.now().plusSeconds(request.getExpireTimeInSeconds());

        reservationRepository.save(reservation);

        for (var item : items) {

            final var existingReservationItem = reservationItemRepository.findByReference(item.getReference());
            if (existingReservationItem != null) {

                if (existingReservationItem.getItemNumber().equals(item.getItemNumber())
                    && ObjectUtils.nullSafeEquals(existingReservationItem.getWarehouseId(), item.getWarehouseId())
                    && ObjectUtils.nullSafeEquals(existingReservationItem.getStoreId(), item.getStoreId())) {

                    log.info("Found existing reservation with reference {} and item {}, update expire time", item.getReference(), item.getItemNumber());
                    existingReservationItem.setExpireTime(expireTime);
                    reservationItemRepository.save(existingReservationItem);

                } else {
                    throw new InputErrorException("reference " + item.getReference() + " is already in use with itemNumber " + existingReservationItem.getItemNumber());
                }

            } else {
                final var reservationItem = ReservationItem.builder()
                    .reservation(reservation)
                    .reservationType(ReservationType.SOFT)
                    .expireTime(expireTime)
                    .reference(item.getReference())
                    .storeId(item.getStoreId())
                    .warehouseId(item.getWarehouseId())
                    .itemNumber(item.getItemNumber())
                    .quantity(1)
                    .outletSale(item.getOutletSale())
                    .build();

                reservationItemRepository.save(reservationItem);
                reservation.getReservationItems().add(reservationItem);
            }
        }

        log.info("<<< createSoftReservation");
        return reservationMapper.reservationToReservationStatus(reservation);
    }

    private void validateSerialDetails(final List<ItemReservation> items) throws InputErrorException {
        for (var item : items) {
            if (item.getStoreId() != null && item.getSerialDetail() != null && !item.getSerialDetail().isEmpty()) {
                var firstSerial = item.getSerialDetail().stream().findFirst().orElseThrow();
                var stockItem = stockItemService.findStockItemBySerialDetails(item.getSerialDetail());
                var itemLabel = firstSerial.getType() + " value " + firstSerial.getValue();
                if (stockItem == null) {
                    throw new InputErrorException(itemLabel + " does not exist in stock");
                } else if (!stockItem.getItemNumber().equals(item.getItemNumber())) {
                    throw new InputErrorException(itemLabel + " does not match itemNumber " + item.getItemNumber());
                } else if (!stockItem.getStoreId().equals(item.getStoreId())) {
                    throw new InputErrorException(itemLabel + " is not in the requested store");
                }else if (item.getOutletSale() != null && item.getOutletSale().equals("Y")) {
                    if(!(stockItem.getRemoved() == null && stockItem.getStatus() == StatusType.IMPERFECT)) {
                        throw new InputErrorException(itemLabel + " is not an outlet item");
                    }
                }
                else if (!(stockItem.getRemoved() == null && stockItem.getStatus() == StatusType.SELLABLE)) {
                    throw new InputErrorException(itemLabel + " is not sellable");
                }
            }
        }
    }

    @Transactional
    public ReservationStatus refreshSoftReservation(final RefreshSoftReservationRequest request) throws InputErrorException {
        log.info(">>> refreshSoftReservation {}", request);

        Reservation reservation = getReservation(request.getRootReference());

        final var expireTime = LocalDateTime.now().plusSeconds(request.getExpireTimeInSeconds());

        for (var item : reservation.getReservationItems()) {
            if (item.getReservationType() == ReservationType.SOFT) {

                if (item.getExpireTime() != null && item.getExpireTime().isBefore(LocalDateTime.now())) {
                    log.info("Tried to refresh reservation that expired at {}", item.getExpireTime());
                    throw new InputErrorException("Reservation with reference " + item.getReference() + " has expired");
                }

                log.info("Extend expire time on reference {} to {}", item.getReference(), expireTime);
                item.setExpireTime(expireTime);
                reservationItemRepository.save(item);
            }
        }

        reservation.setUpdatedAt(LocalDateTime.now());
        reservationRepository.save(reservation);

        log.info("<<< refreshSoftReservation");
        return reservationMapper.reservationToReservationStatus(reservation);
    }

    @Transactional
    public ReservationStatus createHardReservation(final CreateHardReservationRequest request) throws InputErrorException {
        log.info(">>> createHardReservation {}", request);

        Reservation reservation = getReservation(request.getRootReference());
        reservation.setUpdatedAt(LocalDateTime.now());

        for (var item : request.getItems()) {
            var reservationItem = reservation.getReservationItems().stream().filter(it -> it.getReference().equals(item.getReference())).findFirst().orElse(null);
            if (reservationItem == null || (reservationItem.getExpireTime() == null || reservationItem.getExpireTime().isBefore(LocalDateTime.now()))) {
                throw new InputErrorException("Soft reservation with reference " + item.getReference() + " not found");

            } else {
                reservationItem.setReservationType(ReservationType.HARD);
                reservationItem.setExpireTime(null);
                reservationItemRepository.save(reservationItem);
            }
        }

        return reservationMapper.reservationToReservationStatus(reservation);
    }

    @NotNull
    public Reservation getReservation(@NotNull final String rootReference) throws InputErrorException {
        var reservation = reservationRepository.findByReference(rootReference);
        if (reservation == null) {
            throw new InputErrorException("rootReference " + rootReference + " not found");
        }
        return reservation;
    }

    private void validateWarehouseAvailability(final List<ItemReservation> items) throws InputErrorException {
        log.info(">>> validateWarehouseAvailability for {}", items);
        for (final var item : items) {
            if (item.getWarehouseId() != null) {
                final var availability = stockAvailabilityService.getWarehouseStockAvailability(item.getItemNumber());
                if (availability.getAvailableQty() <= 0 && (availability.getPreBackOrderQty() == null || availability.getPreBackOrderQty() == 0)) {
                    throw new InputErrorException("itemNumber " + item.getItemNumber() + " is not available for reservation");
                }
            }
        }
        log.info("<<< validateWarehouseAvailability");
    }

    private void validateStoreAvailability(final List<ItemReservation> items) throws InputErrorException {
        log.info(">>> validateStoreAvailability for {}", items);
        for (final var item : items) {
            final var itemDetails = itemDetailsRepository.findById(item.getItemNumber()).orElse(null);
            if (item.getStoreId() != null && (itemDetails == null || itemDetails.getItemSerialType() != ItemDetailType.ICCID)) {
                final var availability = stockAvailabilityService.getStockAvailability(item.getStoreId(), item.getItemNumber());
                if (availability.getAvailableQty() <= 0 && item.getOutletSale() == null) {
                    throw new InputErrorException("itemNumber " + item.getItemNumber() + " is not available for reservation");
                } else if (availability.getOutletQty() <= 0 && item.getOutletSale() != null) {
                    throw new InputErrorException("itemNumber " + item.getItemNumber() + " is not available for reservation");
                }
            }
        }
        log.info("<<< validateStoreAvailability");
    }

    public CancelReservationResponse cancelReservation(String rootReference, final String reference, String trackingId) throws InputErrorException {
        log.info(">>> cancelReservation rootReference: {} / reference {}", rootReference, reference);

        List<ItemReference> itemsCancelled = new ArrayList<>();

        if (rootReference != null) {
            var reservation = reservationRepository.findByReference(rootReference);
            if (reservation == null) {
                throw new InputErrorException("Found no reservation with rootReference " + rootReference);
            } else {
                log.info("Delete entire reservation with id {}", reservation.getId());
                reservationRepository.delete(reservation);
                itemsCancelled.addAll(reservationMapper.reservationItemsToItemReferences(reservation.getReservationItems()));
            }
        }

        if (reference != null) {
            var reservationItem = reservationItemRepository.findByReference(reference);
            if (reservationItem == null) {
                throw new InputErrorException("Found no item reservation with reference " + reference);
            } else {
                Reservation reservation = reservationItem.getReservation();
                rootReference = reservation.getReference();
                itemsCancelled.add(reservationMapper.reservationItemToItemReference(reservationItem));
                log.info("Delete reservation item {}", reservationItem.getId());

                reservation.getReservationItems().remove(reservationItem);
                reservationItemRepository.deleteById(reservationItem.getId());

                if (reservation.getReservationItems().isEmpty()) {
                    log.info("Reservation with id {} is now empty, so we delete it", reservation.getId());
                    reservationRepository.deleteById(reservation.getId());
                }
            }
        }

        log.info("<<< cancelReservation");

        return CancelReservationResponse.builder()
            .message("Reservation cancelled")
            .result(Result.SUCCESS)
            .trackingId(trackingId)
            .items(itemsCancelled)
            .rootReference(rootReference)
            .build();
    }

    public void deleteExpiredSoftReservations() {
        // Do select and delete to be able to log number deleted
        final var expiredSoftReservations = reservationItemRepository.findAllExpiredSoftReservations();
        if (!expiredSoftReservations.isEmpty()) {
            log.info("Delete {} expired soft reservations", expiredSoftReservations.size());

            for (var reservationItem : expiredSoftReservations) {
                reservationItem.getReservation().getReservationItems().remove(reservationItem);
            }

            reservationItemRepository.deleteAll(expiredSoftReservations);
            log.info("Delete done");
        }
        final var orhpanReservations = reservationRepository.findAllOrphanReservations();
        if (!orhpanReservations.isEmpty()) {
            log.info("Delete {} orhpan reservations", orhpanReservations.size());
            reservationRepository.deleteAll(orhpanReservations);
            log.info("Delete done");
        }
    }

    public ReservationStatus getReservationStatus(String rootReference) throws InputErrorException {
        var reservation = reservationRepository.findByReference(rootReference);
        if (reservation == null) {
            throw new InputErrorException("rootReference " + rootReference + " was not found");
        }
        return reservationMapper.reservationToReservationStatus(reservation);
    }
    public Boolean checkReservationItemStatus(String reference) throws InputErrorException {
        var reservationItem = reservationItemRepository.findByReference(reference);
        return reservationItem != null;
    }
}
