package dk.nuuday.smrbo.stock.services;

import com.github.tomakehurst.wiremock.client.WireMock;
import dk.nuuday.smrbo.events.AbstractShipmentEvent;
import dk.nuuday.smrbo.events.OrderAcceptedEvent;
import dk.nuuday.smrbo.events.stock.DeviceReturnStatusNotification;
import dk.nuuday.smrbo.events.stock.ReturnStatus;
import dk.nuuday.smrbo.events.stock.SerialDetail;
import dk.nuuday.smrbo.model.iris.CreateOrderRequest;
import dk.nuuday.smrbo.platform.rest.validation.Result;
import dk.nuuday.smrbo.stock.EnableTestcontainers;
import dk.nuuday.smrbo.stock.entities.ReturnItem;
import dk.nuuday.smrbo.stock.model.item.ItemReservation;
import dk.nuuday.smrbo.stock.model.reservation.CreateSoftReservationRequest;
import dk.nuuday.smrbo.stock.model.stock.StockReservationResponse;
import dk.nuuday.smrbo.stock.repositories.ReservationRepository;
import dk.nuuday.smrbo.stock.repositories.ReturnItemsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.testcontainers.shaded.org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
class EventReceiverTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private ReturnItemsRepository returnItemsRepository;

    @BeforeEach
    void cleanup() {
        reservationRepository.deleteAll();
    }

    @Autowired
    private KafkaTemplate<String, AbstractShipmentEvent> kafkaTemplate;

    @Autowired
    private KafkaTemplate<String, DeviceReturnStatusNotification> kafkaTemplateReturn;

    @Value("${wiremock.server.port}")
    private int port;

    @Test
    @DisplayName("Cancel reservation after item has been ordered")
    void receiveOrderAcceptedEvent() throws IOException {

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

        var responseEntity = template.exchange("/v1/soft-reservation", HttpMethod.POST, new HttpEntity<>(request), StockReservationResponse.class);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        var response = responseEntity.getBody();
        assertNotNull(response);

        assertEquals(Result.SUCCESS, response.getResult());
        assertEquals("Reservation successful", response.getMessage());
        assertNotNull(response.getReservationStatus());

        assertThat(reservationRepository.findByReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")).isNotNull();

        OrderAcceptedEvent event = OrderAcceptedEvent.builder()
            .orderType(CreateOrderRequest.OrderTypeEnum.CUSTOMER_ORDER.name())
            .shipmentTrackingId("b1d33ea5-5971-4452-80c1-0a3b4247cd86")
            .orderLines(List.of(OrderAcceptedEvent.AcceptedOrderLine.builder().reference("899f9c89-2e63-421d-8292-d9c451ef0857").build()))
            .build();

        kafkaTemplate.send("shipment", event);

        await().atMost(10, SECONDS).untilAsserted(() -> assertThat(reservationRepository.findByReference("b1d33ea5-5971-4452-80c1-0a3b4247cd86")).isNull());
    }

    @Test
    @DisplayName("Device return notification status")
    void testThatWeCanSendDeviceNotificationStatus() {

        mockTokenAuth();

        final var returnItem = ReturnItem.builder()
            .callbackUrl("http://localhost:" + port + "/stockservice/v1/return-item-status")
            .reference("bfa63a1d-e492-4d0b-990a-0aa18eb547c2")
            .build();

        returnItemsRepository.save(returnItem);

        final var request = DeviceReturnStatusNotification.builder()
            .reference("bfa63a1d-e492-4d0b-990a-0aa18eb547c2")
            .returnStatus(ReturnStatus.ACCEPTED_IN_STOCK)
            .statusReason("Received item is incorrect")
            .items(List.of(dk.nuuday.smrbo.events.stock.ReturnItem.builder()
                .itemNumber("600631")
                .serialDetails(List.of(SerialDetail.builder()
                    .type("IMEI")
                    .value("352986116114676")
                    .build()))
                .build()))
            .build();

        stubFor(post(WireMock.urlEqualTo("/stockservice/v1/return-item-status"))
            .withHeader("Authorization", containing("Bearer accesstoken"))
                .willReturn(aResponse()
                    .withStatus(200)
                    .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                    .withBody("{}")));

        kafkaTemplateReturn.send("return-items", request);

        await().atMost(10, SECONDS).untilAsserted(() -> assertThat(returnItemsRepository.findById("bfa63a1d-e492-4d0b-990a-0aa18eb547c2").get().getReference()).isEqualTo("bfa63a1d-e492-4d0b-990a-0aa18eb547c2"));
    }

    private String getResponse(final String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)));
    }

    private void mockIrisItemGet(final String itemNumber) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/stock-item/" + itemNumber))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/" + itemNumber + ".json"))));
    }

    public static void mockTokenAuth() {

        stubFor(post(urlEqualTo("/testtoken"))
            .withRequestBody(containing("testuser"))
            .withRequestBody(containing("testpassword"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody("{\"token_type\":\"Bearer\",\"scope\":\"api://5a1b8a53-3446-4f12-b6a1-67f96c95a9c3/POS.read\",\"expires_in\":5207,\"ext_expires_in\":5207,\"access_token\":\"accesstokenvalue\",\"id_token\":\"idtokenvalue\"}")
            ));
    }
}
