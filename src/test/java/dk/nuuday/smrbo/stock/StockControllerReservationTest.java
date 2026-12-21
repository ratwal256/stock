package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemHardReservation;
import dk.nuuday.smrbo.stock.model.item.ItemReservation;
import dk.nuuday.smrbo.stock.model.item.SerialDetail;
import dk.nuuday.smrbo.stock.model.reservation.CancelReservationResponse;
import dk.nuuday.smrbo.stock.model.reservation.CreateHardReservationRequest;
import dk.nuuday.smrbo.stock.model.reservation.CreateSoftReservationRequest;
import dk.nuuday.smrbo.stock.model.reservation.RefreshSoftReservationRequest;
import dk.nuuday.smrbo.stock.model.reservation.ReservationType;
import dk.nuuday.smrbo.stock.model.stock.BulkStockAvailabilityRequest;
import dk.nuuday.smrbo.stock.model.stock.BulkStockAvailabilityResponse;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.model.stock.StockItems;
import dk.nuuday.smrbo.stock.model.stock.StockReservationResponse;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.ReservationItemRepository;
import dk.nuuday.smrbo.stock.repositories.ReservationRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemDetailRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemEventRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
@AutoConfigureObservability
class StockControllerReservationTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private ReservationItemRepository reservationItemRepository;
    @Autowired
    private StockItemRepository stockItemRepository;
    @Autowired
    private StockItemDetailRepository stockItemDetailRepository;
    @Autowired
    private StockItemEventRepository stockItemEventRepository;
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;


    @BeforeEach
    void cleanup() {
        stockItemRepository.deleteAll();
        reservationItemRepository.deleteAll();
        reservationRepository.deleteAll();
        stockItemDetailRepository.deleteAll();
        stockItemEventRepository.deleteAll();
    }

    @Test
    @DisplayName("Create a soft reservation for a simcard in a store")
    void createSoftReservationForSimCard() throws IOException {

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("348357")
            .itemSerialType(ItemDetailType.ICCID)
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .build());

        mockIrisItemGet("348357");

        final var request = CreateSoftReservationRequest.builder()
            .rootReference("f59fe9ef-cb79-4e71-90ec-22cc5d2a258c")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("348357")
                .storeId(1001)
                .reference("d688143a-7112-45b1-a6bd-71586a351d09")
                .build()))
            .build();

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.SUCCESS, response.getResult());
        assertEquals("Reservation successful", response.getMessage());
        assertNotNull(response.getReservationStatus());
    }

    @Test
    @DisplayName("Create a soft reservation from the warehouse")
    void createSoftReservation() throws IOException {

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("600631")
            .itemSerialType(ItemDetailType.IMEI)
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .build());

        mockIrisItemBulk("600631");
        mockIrisItemGet("600631");

        final var request = CreateSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("600631")
                .warehouseId(1)
                .reference("899f9c89-2e63-421d-8292-d9c451ef0857")
                .serialDetail(List.of(SerialDetail.builder()
                    .type(ItemDetailType.IMEI)
                    .value("354474079117445") // Should not be validated because wherehouseId is set
                    .build()))
                .build()))
            .build();

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.SUCCESS, response.getResult());
        assertEquals("Reservation successful", response.getMessage());
        assertNotNull(response.getReservationStatus());

        var status = response.getReservationStatus();
        assertNotNull(status.getCreatedAt());
        assertNotNull(status.getUpdatedAt());
        assertEquals("b1d33ea5-5971-4452-80c1-0a3b4247cd86", status.getRootReference());

        assertThat(status.getItems()).hasSize(1);
        assertThat(status.getItems()).extracting("itemNumber", "reservationType", "warehouseId", "storeId")
            .contains(tuple("600631", ReservationType.SOFT, 1, null));
        assertThat(status.getItems().get(0).getExpireTime()).isNotNull();

        // Verify that we now have 1 reserved
        final var bulkRequest = new BulkStockAvailabilityRequest(StockItems.builder()
            .itemNumber(List.of("600631"))
            .build());

        var statusEntity = template.exchange("/v1/bulk-availability", HttpMethod.POST, new HttpEntity<>(bulkRequest), BulkStockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, statusEntity.getStatusCode());

        var statusResult = statusEntity.getBody();
        assertNotNull(statusResult);

        assertThat(statusResult.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(statusResult.getTrackingId()).isNotEmpty();
        assertThat(statusResult.getMessage()).isEqualTo("Returning stock availability");
    }

    @Test
    @DisplayName("Create a soft reservation in a store using serial details")
    void createSoftReservationInStoreWithSerialDetails() throws IOException {

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("600631")
            .itemSerialType(ItemDetailType.IMEI)
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .build());

        mockIrisItemBulk("600631");
        mockIrisItemGet("600631");
        mockIrisProductCatalogGet("602152");
        mockIrisProductCatalogGet("600631");

        final var request = CreateSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("600631")
                .storeId(1001)
                .reference("899f9c89-2e63-421d-8292-d9c451ef0857")
                .serialDetail(List.of(SerialDetail.builder()
                    .type(ItemDetailType.IMEI)
                    .value("354474079117445")
                    .build()))
                .build()))
            .build();

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.INPUT_ERROR, response.getResult());
        assertEquals("IMEI value 354474079117445 does not exist in stock", response.getMessage());

        StockItem storeItem = StockItem.builder() // We need to have one in stock for availability check
            .storeId(1001)
            .itemNumber("602152")
            .added(LocalDateTime.now())
            .costPrice(BigDecimal.ONE)
            .status(StatusType.SELLABLE)
            .location(LocationType.IN_STORE)
            .currentValue(BigDecimal.ONE)
            .build();

        var itemDetail = StockItemDetail.builder()
            .stockItem(storeItem)
            .detail(ItemDetailType.IMEI)
            .value("354474079117445")
            .build();
        stockItemDetailRepository.save(itemDetail);
        stockItemRepository.save(storeItem);

        responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());

        response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.INPUT_ERROR, response.getResult());
        assertEquals("IMEI value 354474079117445 does not match itemNumber 600631", response.getMessage());

        StockItem stockItem = StockItem.builder() // We need to have one in stock for availability check
            .storeId(1001)
            .itemNumber("600631")
            .added(LocalDateTime.now())
            .costPrice(BigDecimal.ONE)
            .status(StatusType.SELLABLE)
            .location(LocationType.IN_STORE)
            .currentValue(BigDecimal.ONE)
            .build();

        var itemDetail2 = StockItemDetail.builder()
            .stockItem(stockItem)
            .detail(ItemDetailType.IMEI)
            .value("352462073210177")
            .build();
        stockItemDetailRepository.save(itemDetail2);
        stockItemRepository.save(stockItem);

        request.getItems().get(0).getSerialDetail().get(0).setValue("352462073210177");

        responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);

        response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals("Reservation successful", response.getMessage());
        assertEquals(Result.SUCCESS, response.getResult());

        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        assertNotNull(response.getReservationStatus());

        var status = response.getReservationStatus();
        assertNotNull(status.getCreatedAt());
        assertNotNull(status.getUpdatedAt());
        assertEquals("b1d33ea5-5971-4452-80c1-0a3b4247cd86", status.getRootReference());

        assertThat(status.getItems()).hasSize(1);
        assertThat(status.getItems()).extracting("itemNumber", "reservationType", "warehouseId", "storeId")
            .contains(tuple("600631", ReservationType.SOFT, null, 1001));
        assertThat(status.getItems().get(0).getExpireTime()).isNotNull();

        // Verify that we now have 1 reserved
        final var bulkRequest = new BulkStockAvailabilityRequest(StockItems.builder()
            .itemNumber(List.of("600631"))
            .build());

        var statusEntity = template.exchange("/v1/bulk-availability", HttpMethod.POST, new HttpEntity<>(bulkRequest), BulkStockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, statusEntity.getStatusCode());

        var statusResult = statusEntity.getBody();
        assertNotNull(statusResult);

        assertThat(statusResult.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(statusResult.getTrackingId()).isNotEmpty();
        assertThat(statusResult.getMessage()).isEqualTo("Returning stock availability");
    }

    @Test
    @DisplayName("Do not allow reuse of reference soft reservation")
    void rejectReuseOfReferenceOnSoftReservation() throws IOException {

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("600631")
            .itemSerialType(ItemDetailType.IMEI)
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .build());

        mockIrisItemBulk("600631");
        mockIrisItemGet("600631");
        mockIrisProductCatalogGet("600631");
        mockIrisItemGet("602152");

        final var request = CreateSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("600631")
                .warehouseId(1)
                .reference("899f9c89-2e63-421d-8292-d9c451ef0857")
                .build()))
            .build();

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.SUCCESS, response.getResult());
        assertEquals("Reservation successful", response.getMessage());
        assertNotNull(response.getReservationStatus());

        // Allow another call with exact same values, will just set new expire time
        responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.SUCCESS, response.getResult());
        assertEquals("Reservation successful", response.getMessage());
        assertNotNull(response.getReservationStatus());

        // Reject if we change from warehouse to store
        StockItem storeItem = StockItem.builder() // We need to have one in stock for availability check
            .storeId(1001)
            .itemNumber("600631")
            .added(LocalDateTime.now())
            .costPrice(BigDecimal.ONE)
            .status(StatusType.SELLABLE)
            .location(LocationType.IN_STORE)
            .currentValue(BigDecimal.ONE)
            .build();
        stockItemRepository.saveAndFlush(storeItem);

        request.getItems().get(0).setStoreId(1001);
        request.getItems().get(0).setWarehouseId(null);
        responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());

        response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.INPUT_ERROR, response.getResult());
        assertEquals("reference 899f9c89-2e63-421d-8292-d9c451ef0857 is already in use with itemNumber 600631", response.getMessage());

        // Reject if we change item number
        request.getItems().get(0).setStoreId(null);
        request.getItems().get(0).setWarehouseId(1);
        request.getItems().get(0).setItemNumber("602152");
        responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());

        response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.INPUT_ERROR, response.getResult());
        assertEquals("reference 899f9c89-2e63-421d-8292-d9c451ef0857 is already in use with itemNumber 600631", response.getMessage());
    }

    @Test
    @DisplayName("Test that soft reservation can be extended")
    void refreshSoftReservation() throws IOException {

        mockIrisItemBulk("600631");
        mockIrisItemGet("600631");

        final var request = CreateSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("600631")
                .warehouseId(1)
                .reference("899f9c89-2e63-421d-8292-d9c451ef0857")
                .build()))
            .build();

        final var firstExpireTime = LocalDateTime.now().plusSeconds(3600);

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        assertNotNull(responseEntity.getBody());
        assertThat(responseEntity.getBody().getReservationStatus().getItems().get(0).getExpireTime()).isEqualToIgnoringSeconds(firstExpireTime);

        final var updateRequest = RefreshSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(7200)
            .build();

        final var updatedExpireTime = LocalDateTime.now().plusSeconds(7200);

        var refreshedEntity = template.exchange("/v1/soft-reservation/refresh", HttpMethod.POST, new HttpEntity<>(updateRequest), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, refreshedEntity.getStatusCode());

        var duplicateResponse = refreshedEntity.getBody();
        assertNotNull(duplicateResponse);

        assertThat(duplicateResponse.getReservationStatus().getItems().get(0).getExpireTime()).isEqualToIgnoringSeconds(updatedExpireTime);
    }

    @Test
    @DisplayName("Test that soft reservation cannot be extended if expired")
    void testRefreshExpiredReservation() throws IOException, InterruptedException {

        mockIrisItemBulk("600631");
        mockIrisItemGet("600631");

        final var request = CreateSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(1)
            .items(List.of(ItemReservation.builder()
                .itemNumber("600631")
                .warehouseId(1)
                .reference("899f9c89-2e63-421d-8292-d9c451ef0857")
                .build()))
            .build();

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        Thread.sleep(2000);

        final var updateRequest = RefreshSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(7200)
            .build();

        var refreshedEntity = template.exchange("/v1/soft-reservation/refresh", HttpMethod.POST, new HttpEntity<>(updateRequest), StockReservationResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, refreshedEntity.getStatusCode());

        var response = refreshedEntity.getBody();

        assertThat((response)).isNotNull();
        assertThat(response.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getMessage()).isEqualTo("Reservation with reference 899f9c89-2e63-421d-8292-d9c451ef0857 has expired");

        assertNotNull(response);
    }

    @Test
    @DisplayName("Create a soft reservation from a local store without item in stock")
    void createSoftReservationFromLocalStoreWithoutItemInStock() throws IOException {

        mockIrisProductCatalogGet("600631");

        final var request = CreateSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("600631")
                .storeId(1)
                .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
                .build()))
            .build();

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.INPUT_ERROR, response.getResult());
        assertEquals("itemNumber 600631 is not available for reservation", response.getMessage());
        assertNull(response.getReservationStatus());
    }

    @Test
    @DisplayName("Test that we can cancel reservation again")
    void cancelReservation() throws IOException {

        mockIrisItemBulk("600631");
        mockIrisItemGet("600631");

        final var request = CreateSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("600631")
                .warehouseId(1)
                .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
                .build()))
            .build();

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        final var bulkRequest = new BulkStockAvailabilityRequest(StockItems.builder()
            .itemNumber(List.of("600631"))
            .build());

        var availabilityEntity = template.exchange("/v1/bulk-availability", HttpMethod.POST, new HttpEntity<>(bulkRequest), BulkStockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, availabilityEntity.getStatusCode());

        var availabilityResponse = availabilityEntity.getBody();
        assertNotNull(availabilityResponse);

        assertThat(availabilityResponse.getItemsAvailabilities().get(0).getWarehouses()).isNotEmpty();

        var cancelEntity = template.exchange("/v1/cancel-reservation?reference=b1d33ea5-5971-4452-80c1-0a3b4247cd86", HttpMethod.DELETE, null, CancelReservationResponse.class);
        assertEquals(HttpStatus.OK, cancelEntity.getStatusCode());

        // Verify that Reservation entry is deleted if all items got deleted
        var reservation = reservationRepository.findByReference(request.getRootReference());
        assertThat(reservation).isNull();

        availabilityEntity = template.exchange("/v1/bulk-availability", HttpMethod.POST, new HttpEntity<>(bulkRequest), BulkStockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, availabilityEntity.getStatusCode());

        availabilityResponse = availabilityEntity.getBody();
        assertNotNull(availabilityResponse);
    }

    @Test
    @DisplayName("Test that we can partially cancel reservation")
    void cancelReservationPartially() throws IOException {

        mockIrisItemGet("600631");
        mockIrisItemGet("338017");

        final var request = CreateSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(
                ItemReservation.builder()
                    .itemNumber("600631")
                    .warehouseId(1)
                    .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
                    .build(),
                ItemReservation.builder()
                    .itemNumber("338017")
                    .warehouseId(1)
                    .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd87")
                    .build()))
            .build();

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var cancelEntity = template.exchange("/v1/cancel-reservation?reference=b1d33ea5-5971-4452-80c1-0a3b4247cd87", HttpMethod.DELETE, null, CancelReservationResponse.class);
        assertEquals(HttpStatus.OK, cancelEntity.getStatusCode());

        // Verify that Reservation entry is not deleted if all items did not get deleted
        var reservation = reservationRepository.findByReference(request.getRootReference());
        assertThat(reservation).isNotNull();
        assertThat(reservation.getReservationItems()).hasSize(1);
        assertThat(reservation.getReservationItems().get(0).getReference()).isEqualTo("b1d33ea5-5971-4452-80c1-0a3b4247cd86");
    }

    @Test
    @DisplayName("Test that we can cancel reservation by rootReference")
    void cancelReservationFullyByRootReference() throws IOException {

        mockIrisItemGet("600631");
        mockIrisItemGet("338017");

        final var request = CreateSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(
                ItemReservation.builder()
                    .itemNumber("600631")
                    .warehouseId(1)
                    .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
                    .build(),
                ItemReservation.builder()
                    .itemNumber("338017")
                    .warehouseId(1)
                    .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd87")
                    .build()))
            .build();

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var cancelEntity = template.exchange("/v1/cancel-reservation?rootReference=b1d33ea5-5971-4452-80c1-0a3b4247cd86", HttpMethod.DELETE, null, CancelReservationResponse.class);
        assertEquals(HttpStatus.OK, cancelEntity.getStatusCode());

        // Verify that Reservation entry is not deleted if all items did not get deleted
        var reservation = reservationRepository.findByReference(request.getRootReference());
        assertThat(reservation).isNull();
    }

    @Test
    @DisplayName("Test that we get input error if trying to cancel unknown reservation by reference")
    void cancelReservationNotFoundByReference() {

        var cancelEntity = template.exchange("/v1/cancel-reservation?reference=dummy", HttpMethod.DELETE, null, CancelReservationResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, cancelEntity.getStatusCode());

        var response = cancelEntity.getBody();
        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getMessage()).isEqualTo("Found no item reservation with reference dummy");
        assertThat(response.getTrackingId()).isNotEmpty();
    }

    @Test
    @DisplayName("Test that we get input error if trying to cancel unknown reservation by rootReference")
    void cancelReservationNotFoundById() {

        var cancelEntity = template.exchange("/v1/cancel-reservation?rootReference=100", HttpMethod.DELETE, null, CancelReservationResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, cancelEntity.getStatusCode());

        var response = cancelEntity.getBody();
        assertNotNull(response);
        assertThat(response.getResult()).isEqualTo(Result.INPUT_ERROR);
        assertThat(response.getMessage()).isEqualTo("Found no reservation with rootReference 100");
        assertThat(response.getTrackingId()).isNotEmpty();
    }

    @Test
    @DisplayName("Create a soft reservation from the warehouse and upgrade to hard reservation")
    void createSoftReservationAndUpgradeToHard() throws IOException {

        mockIrisItemBulk("600631");
        mockIrisItemGet("600631");

        final var request = CreateSoftReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .itemNumber("600631")
                .warehouseId(1)
                .reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
                .build()))
            .build();

        var createSoftEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, createSoftEntity.getStatusCode());

        var softResponse = createSoftEntity.getBody();
        assertThat(softResponse).isNotNull();
        assertEquals("Reservation successful", softResponse.getMessage());
        assertEquals(Result.SUCCESS, softResponse.getResult());
        assertNotNull(softResponse.getReservationStatus());

        final var hardRequest = CreateHardReservationRequest.builder()
            .rootReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .items(List.of(ItemHardReservation.builder().reference("b1d33ea5-5971-4452-80c1-0a3b4247cd86").build()))
            .build();

        var responseEntity = template.exchange("/v1/hard-reservation", HttpMethod.POST, new HttpEntity<>(hardRequest), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals("Reservation successful", response.getMessage());
        assertEquals(Result.SUCCESS, response.getResult());
        assertNotNull(response.getReservationStatus());

        var status = response.getReservationStatus();
        assertNotNull(status.getCreatedAt());
        assertNotNull(status.getUpdatedAt());
        assertEquals("b1d33ea5-5971-4452-80c1-0a3b4247cd86", status.getRootReference());

        assertThat(status.getItems()).hasSize(1);
        assertThat(status.getItems()).extracting("itemNumber", "reservationType", "warehouseId", "storeId", "expireTime")
            .contains(tuple("600631", ReservationType.HARD, 1, null, null));

        // Verify that we now have 1 reserved
        final var bulkRequest = new BulkStockAvailabilityRequest(StockItems.builder()
            .itemNumber(List.of("600631"))
            .build());

        var statusEntity = template.exchange("/v1/bulk-availability", HttpMethod.POST, new HttpEntity<>(bulkRequest), BulkStockAvailabilityResponse.class);
        assertEquals(HttpStatus.OK, statusEntity.getStatusCode());

        var statusResult = statusEntity.getBody();
        assertNotNull(statusResult);

        assertThat(statusResult.getResult()).isEqualTo(Result.SUCCESS);
        assertThat(statusResult.getTrackingId()).isNotEmpty();
        assertThat(statusResult.getMessage()).isEqualTo("Returning stock availability");
    }

    @DisplayName("Test that we get input error on missing or invalid required fields")
    @Test
    void testInputValidationOnCreateReservation() {

        final var request = CreateSoftReservationRequest.builder()
            .expireTimeInSeconds(3600)
            .items(List.of(ItemReservation.builder()
                .warehouseId(1)
                .reference("899f9c89-2e63-421d-8292-d9c451ef0857899f9c89-2e63-421d-8292-d9c451ef0857")
                .build()))
            .build();

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.INPUT_ERROR, response.getResult());
        assertEquals("items[0].itemNumber: must not be empty, items[0].reference: Can be up to 36 characters, rootReference: must not be empty", response.getMessage());
        assertNull(response.getReservationStatus());
    }

    private String getResponse(final String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)));
    }

    private void mockIrisItemBulk(final String... itemNumbers) throws IOException {
        // build id string if more than 1
        final String itemNumbersString = String.join(",", itemNumbers);
        stubFor(post(urlEqualTo("/mockIris/v1/stock-item")).withRequestBody(containing(getBulkRequestString(itemNumbers)))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/" + itemNumbersString + "_bulk.json"))));
    }

    private void mockIrisItemGet(final String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/stock-item/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/" + itemNumber + ".json"))));
    }

    private void mockIrisProductCatalogGet(final String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/item-catalog/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/product-catalog-" + itemNumber + ".json"))));
    }

    private String getBulkRequestString(String... itemNumbers) {
        String[] items = new String[itemNumbers.length];
        for (int i = 0; i < itemNumbers.length; i++) {
            items[i] = "{\"itemNumber\":\"" + itemNumbers[i] + "\"}";
        }
        return "[" + String.join(",", items) + "]";
    }
}
