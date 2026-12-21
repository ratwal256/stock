package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.model.shipping.CustomerShipmentsResponse;
import dk.nuuday.smrbo.model.shipping.StorePickupShipment;
import dk.nuuday.smrbo.model.shipping.StoreShipment;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ShipmentItemStatus;
import dk.nuuday.smrbo.stock.model.worktasks.PendingWorkTasksResponse;
import dk.nuuday.smrbo.stock.model.worktasks.WorkTaskType;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.services.facade.ShippingFacadeService;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.stream.IntStream;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@ActiveProfiles("unittest")
@EnableTestcontainers
class WorkTasksControllerTest {

    final PageRequest page = PageRequest.of(0, 1, Sort.Direction.ASC, "updatedAt");
    @Autowired
    TestRestTemplate template;
    @MockBean
    ShippingFacadeService shippingFacadeService;
    @MockBean
    StockItemRepository stockItemRepository;

    private final int storeId = 1234;

    @BeforeEach
    void before() {
        mockGetStore(storeId);
        when(shippingFacadeService.getStorePickupShipments(storeId, ShipmentItemStatus.CREATED, null, null, null, 0, 1, Sort.Direction.ASC))
            .thenReturn(customerShipmentsResponseWithStorePickupItemCount(0));
        when(shippingFacadeService.getStorePickupShipments(storeId, ShipmentItemStatus.CANCEL_CREATED, null, null, null, 0, 1, Sort.Direction.ASC))
            .thenReturn(customerShipmentsResponseWithStorePickupItemCount(0));
        when(shippingFacadeService.itemsInTransit(storeId))
            .thenReturn(Collections.emptyList());
        when(stockItemRepository.findAllByStoreIdAndStatus(anyInt(), any(StatusType.class), any(PageRequest.class)))
            .thenReturn(new PageImpl<>(Collections.emptyList()));
    }

    @Test
    void testNewReservation() {
        when(shippingFacadeService.getStorePickupShipments(storeId, ShipmentItemStatus.CREATED, null, null, null, 0, 1, Sort.Direction.ASC))
            .thenReturn(customerShipmentsResponseWithStorePickupItemCount(1));

        var response = getPendingWorkForStoreId(storeId);

        verifyResponse(response, WorkTaskType.NEW_RESERVATION);
    }

    @Test
    void testNewCancelledReservation() {
        when(shippingFacadeService.getStorePickupShipments(storeId, ShipmentItemStatus.CANCEL_CREATED, null, null, null, 0, 1, Sort.Direction.ASC))
            .thenReturn(customerShipmentsResponseWithStorePickupItemCount(1));

        var response = getPendingWorkForStoreId(storeId);

        verifyResponse(response, WorkTaskType.CANCELLED_RESERVATION);
    }

    @Test
    void testShipmentReceiving() {
        when(shippingFacadeService.itemsInTransit(storeId))
            .thenReturn(Collections.singletonList(new StoreShipment()));

        var response = getPendingWorkForStoreId(storeId);

        verifyResponse(response, WorkTaskType.SHIPMENT_RECEIVING);
    }

    @Test
    void testVisitation() {
        when(stockItemRepository.findAllByStoreIdAndStatus(storeId, StatusType.VISITATION, page))
            .thenReturn(new PageImpl<>(Collections.singletonList(new StockItem())));

        var response = getPendingWorkForStoreId(storeId);

        verifyResponse(response, WorkTaskType.VISITATION);
    }

    @Test
    void testPendingShipment() {
        when(stockItemRepository.findAllByStoreIdAndStatus(storeId, StatusType.PENDING_SHIPMENT, page))
            .thenReturn(new PageImpl<>(Collections.singletonList(new StockItem())));

        var response = getPendingWorkForStoreId(storeId);

        verifyResponse(response, WorkTaskType.PENDING_SHIPMENT);
    }

    @Nullable
    private PendingWorkTasksResponse getPendingWorkForStoreId(int storeId) {
        return template.getForEntity("/v1/work-tasks/{storeId}", PendingWorkTasksResponse.class, storeId).getBody();
    }

    private void verifyResponse(PendingWorkTasksResponse pendingWork, WorkTaskType pendingShipment) {
        assertThat(pendingWork.getWorkTasks().size()).isEqualTo(1);
        assertThat(pendingWork.getWorkTasks().getFirst().getStoreId()).isEqualTo(storeId);
        assertThat(pendingWork.getWorkTasks().getFirst().getType()).isEqualTo(pendingShipment);
    }

    private CustomerShipmentsResponse customerShipmentsResponseWithStorePickupItemCount(int itemCount) {
        CustomerShipmentsResponse response = new CustomerShipmentsResponse();
        response.setTotalNumberOfItems((long) itemCount);

        response.setStorePickupShipments(IntStream.range(0, itemCount)
            .mapToObj(value -> new StorePickupShipment())
            .toList());
        return response;
    }

    private void mockGetStore(Integer storeId) {
        stubFor(get(urlEqualTo("/mockStore/v1/store/" + storeId))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/store/store-" + storeId + ".json"))));
    }

    private String getResponse(final String path) {
        try {
            return new String(Files.readAllBytes(Paths.get(path)));
        } catch (IOException e) {
            fail("Could not read file: " + path, e);
        }
        return null;
    }
}
