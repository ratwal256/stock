package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.frontend.FrontendNotification;
import dk.nuuday.smrbo.stock.model.item.ShipmentItemStatus;
import dk.nuuday.smrbo.stock.model.worktasks.PendingWorkTasksResponse;
import dk.nuuday.smrbo.stock.model.worktasks.WorkTask;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.facade.ShippingFacadeService;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import javax.annotation.Nonnull;
import java.util.ArrayList;

import static dk.nuuday.smrbo.stock.model.worktasks.WorkTaskType.CANCELLED_RESERVATION;
import static dk.nuuday.smrbo.stock.model.worktasks.WorkTaskType.NEW_RESERVATION;
import static dk.nuuday.smrbo.stock.model.worktasks.WorkTaskType.PENDING_SHIPMENT;
import static dk.nuuday.smrbo.stock.model.worktasks.WorkTaskType.SHIPMENT_RECEIVING;
import static dk.nuuday.smrbo.stock.model.worktasks.WorkTaskType.VISITATION;

@Service
@Slf4j
@RequiredArgsConstructor
public class WorkTasksService {
    private final Tracer tracer;
    private final ShippingFacadeService shippingFacadeService;
    private final StockItemRepository stockItemRepository;
    private final FrontendNotifierService frontendNotifierService;

    public PendingWorkTasksResponse getPendingWorkTasks(@Nonnull Integer storeId) {

        final var workTasks = new ArrayList<WorkTask>();

        final var newReservations = shippingFacadeService.getStorePickupShipments(storeId, ShipmentItemStatus.CREATED, null, null, null, 0, 1, Sort.Direction.ASC);
        if (newReservations.getTotalNumberOfItems() > 0) {
            final var oldest = newReservations.getStorePickupShipments().get(0).getCreatedAt();
            workTasks.add(WorkTask.builder()
                .type(NEW_RESERVATION)
                .storeId(storeId)
                .totalTasks(newReservations.getTotalNumberOfItems())
                .oldestTask(oldest)
                .build());
        }

        final var newCancelledReservations = shippingFacadeService.getStorePickupShipments(storeId, ShipmentItemStatus.CANCEL_CREATED, null, null, null, 0, 1, Sort.Direction.ASC);
        if (newCancelledReservations.getTotalNumberOfItems() > 0) {
            final var oldest = newCancelledReservations.getStorePickupShipments().get(0).getCreatedAt();
            workTasks.add(WorkTask.builder()
                .type(CANCELLED_RESERVATION)
                .storeId(storeId)
                .totalTasks(newCancelledReservations.getTotalNumberOfItems())
                .oldestTask(oldest)
                .build());
        }

        final var shipments = shippingFacadeService.itemsInTransit(storeId);
        if (!shipments.isEmpty()) {
            workTasks.add(WorkTask.builder()
                .type(SHIPMENT_RECEIVING)
                .storeId(storeId)
                .totalTasks((long) shipments.size())
                .oldestTask(shipments.get(0).getCreatedDate())
                .build());
        }

        final var page = PageRequest.of(0, 1, Sort.Direction.ASC, "updatedAt");
        final var visitationItems = stockItemRepository.findAllByStoreIdAndStatus(storeId, StatusType.VISITATION, page);
        if (visitationItems.getTotalElements() > 0) {
            final var oldest = visitationItems.getContent().get(0).getUpdatedAt();
            workTasks.add(WorkTask.builder()
                .type(VISITATION)
                .storeId(storeId)
                .totalTasks(visitationItems.getTotalElements())
                .oldestTask(oldest)
                .build());
        }

        final var pendingShipmentItems = stockItemRepository.findAllByStoreIdAndStatus(storeId, StatusType.PENDING_SHIPMENT, page);
        if (pendingShipmentItems.getTotalElements() > 0) {
            final var oldest = pendingShipmentItems.getContent().get(0).getUpdatedAt();
            workTasks.add(WorkTask.builder()
                .type(PENDING_SHIPMENT)
                .storeId(storeId)
                .totalTasks(pendingShipmentItems.getTotalElements())
                .oldestTask(oldest)
                .build());
        }

        return PendingWorkTasksResponse.builder()
            .trackingId(getTrackingId())
            .result(Result.SUCCESS)
            .message("Returning pending work tasks for store")
            .workTasks(workTasks)
            .build();
    }

    private String getTrackingId() {
        if (tracer != null) {
            final Span currentSpan = tracer.currentSpan();
            return currentSpan != null ? currentSpan.context().traceId() : "";
        }
        return null;
    }

    public void sendNotification(@Nonnull final Integer storeId) {
        frontendNotifierService.sendNotificationToFrontend(FrontendNotification.builder()
            .type("workTasks")
            .storeId(storeId)
            .payload("update")
            .build());
    }

    public void sendStockUpdateNotification(@Nonnull final StatusType status, @Nonnull final Integer storeId) {
        if (status == StatusType.VISITATION || status == StatusType.PENDING_SHIPMENT) {
            sendNotification(storeId);
        }
    }
}
