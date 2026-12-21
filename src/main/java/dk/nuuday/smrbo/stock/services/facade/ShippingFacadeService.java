package dk.nuuday.smrbo.stock.services.facade;

import dk.nuuday.smrbo.model.shipping.BasketOverviewItem;
import dk.nuuday.smrbo.model.shipping.BasketResponse;
import dk.nuuday.smrbo.model.shipping.BulkUpdateBasket;
import dk.nuuday.smrbo.model.shipping.CustomerShipmentsResponse;
import dk.nuuday.smrbo.model.shipping.DistributionKeyListResponse;
import dk.nuuday.smrbo.model.shipping.DistributionKeyResponse;
import dk.nuuday.smrbo.model.shipping.OrderItemPendingShipment;
import dk.nuuday.smrbo.model.shipping.StorePickupShipment;
import dk.nuuday.smrbo.model.shipping.StoreShipment;
import dk.nuuday.smrbo.shipping.BasketApi;
import dk.nuuday.smrbo.shipping.CustomerShipmentApi;
import dk.nuuday.smrbo.shipping.DistributionKeyApi;
import dk.nuuday.smrbo.shipping.OrdersApi;
import dk.nuuday.smrbo.shipping.StoreShipmentApi;
import dk.nuuday.smrbo.stock.model.item.ShipmentItemStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class ShippingFacadeService {

    private final StoreShipmentApi storeShipmentApi;
    private final CustomerShipmentApi customerShipmentApi;
    private final DistributionKeyApi distributionKeyApi;
    private final BasketApi basketApi;
    private final OrdersApi ordersApi;

    public CustomerShipmentsResponse getStorePickupShipments(final Integer storeId,
                                                             final ShipmentItemStatus status,
                                                             final String searchInput,
                                                             final LocalDate fromDate,
                                                             final LocalDate toDate,
                                                             final Integer page,
                                                             final Integer size,
                                                             final Sort.Direction sortDirection) {
        log.info("Getting shipments for store {}, status {}, searchInput {}", storeId, status, searchInput);
        return customerShipmentApi.listStorePickupShipments(page, size, storeId, status != null ? status.toString() : null, searchInput, fromDate, toDate, sortDirection.toString());
    }

    public Optional<StorePickupShipment> getStorePickupShipment(final String orderId) {
        log.info("getStorePickupShipment {}", orderId);
        var response = customerShipmentApi.getStorePickupShipment(orderId);

        if (response.getResult() == CustomerShipmentsResponse.ResultEnum.SUCCESS && !response.getStorePickupShipments().isEmpty()) {
            return Optional.of(response.getStorePickupShipments().get(0));
        }

        return Optional.empty();
    }

    public List<StoreShipment> itemsInTransit(final Integer storeId) {
        try {

            log.info("Getting shipments in transit for store {}", storeId);
            final var storeShipments = storeShipmentApi.getStoreShipmentsByStoreId(storeId, null);
            log.info("Got shipments in transit for store {}", storeId);
            return storeShipments.getShipments();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                return Collections.emptyList();
            }
            log.error("Error getting shipments in transit for store {}", storeId, e);
        }
        return Collections.emptyList();
    }

    public Optional<DistributionKeyResponse> getDistributionKey(final Long id) {
        log.info("Getting distribution key {}", id);
        try {
            DistributionKeyListResponse distributionKeyListResponse = distributionKeyApi.getDistributionKey(id);
            if (distributionKeyListResponse.getResult() == DistributionKeyListResponse.ResultEnum.SUCCESS && !distributionKeyListResponse.getDistributionKeyResponses().isEmpty()) {
                final var response = distributionKeyListResponse.getDistributionKeyResponses().get(0);
                log.info("Returning distribution key with name {}", response.getName());
                return Optional.of(response);
            }
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.BAD_REQUEST) {
                return Optional.empty();
            }
            log.error("Error getting distribution key {}", id, e);
        }

        return Optional.empty();
    }

    public List<BasketOverviewItem> getBasketItems(@NotNull final Integer storeId) {
        log.info("Getting basket overview for store {}", storeId);
        final var basket = basketApi.getCurrentBasket(storeId);
        return basket.getBasket().getItems() != null ? basket.getBasket().getItems() : new ArrayList<>();
    }

    public List<OrderItemPendingShipment> getOrderItemsPendingShipment(@NotNull final Integer storeId) {
        log.info("Getting order items pending shipment for store {}", storeId);
        return ordersApi.getOrderItemsPendingShipment(storeId);
    }

    public void bulkAddAutomaticReplenishment(@NotNull Integer storeId, @NotNull Map<String, Integer> itemsToOrder) {
        BasketResponse basketResponse = basketApi.bulkAddAutomaticReplenishment(storeId, new BulkUpdateBasket().items(itemsToOrder));
        if (basketResponse.getResult() != BasketResponse.ResultEnum.SUCCESS) {
            log.error("Unable to bulk add automatic replenishment for store {}, {}", storeId, basketResponse);
        }
    }
}
