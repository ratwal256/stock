package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.platform.rest.validation.InternalErrorException;
import dk.nuuday.smrbo.stock.EnableTestcontainers;
import dk.nuuday.smrbo.stock.entities.AutomaticReplenishment;
import dk.nuuday.smrbo.stock.entities.AutomaticReplenishmentStore;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.model.replenisment.UsageCategory;
import dk.nuuday.smrbo.stock.repositories.AutomaticReplenishmentRepository;
import dk.nuuday.smrbo.stock.repositories.AutomaticReplenishmentStoreRepository;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.put;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
class AutomaticReplenishmentServiceTest {
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;
    @Autowired
    private AutomaticReplenishmentStoreRepository automaticReplenishmentStoreRepository;
    @Autowired
    private AutomaticReplenishmentRepository automaticReplenishmentRepository;
    @Autowired
    AutomaticReplenishmentService service;

    @BeforeEach
    void setUp() {
        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("601403")
            .description("iPhone 17")
            .build());
    }

    @AfterEach
    void cleanup() {
        automaticReplenishmentStoreRepository.deleteAll();
        automaticReplenishmentRepository.deleteAll();
        itemDetailsRepository.deleteAll();
    }

    @Test
    void executeAutomaticReplenishment() throws InternalErrorException, IOException {
        mockGetStores();
        mockGetDistributionKey(12);
        mockEmptyBasket(7800);
        mockPendingShipment(7800);
        mockEmptyBasket(7817);
        mockPendingShipment(7817);
        mockEmptyBasket(7858);
        mockPendingShipment(7858);
        mockEmptyBasket(7859);
        mockPendingShipment(7859);
        mockEmptyBasket(7863);
        mockPendingShipment(7863);

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("601404")
            .description("iPhone 18")
            .build());

        var automaticReplenishment = automaticReplenishmentRepository.save(AutomaticReplenishment.builder()
            .itemNumber("601404")
            .defaultMinimumStock(10)
            .defaultAutomaticAdjustment(false)
            .lowUsageAutomaticAdjustment(Boolean.TRUE)
            .highUsageMinimumStock(50)
            .distributionKeyId(12L)
            .build());

        automaticReplenishmentStoreRepository.save(AutomaticReplenishmentStore.builder()
            .automaticReplenishment(automaticReplenishment)
            .storeId(7800)
            .minimumStock(5)
            .automaticAdjustment(true)
            .usageCategory(UsageCategory.LOW)
            .averageWeeklyUsage(45)
            .build());

        automaticReplenishmentStoreRepository.save(AutomaticReplenishmentStore.builder()
            .automaticReplenishment(automaticReplenishment)
            .storeId(7817)
            .minimumStock(5)
            .usageCategory(UsageCategory.LOW)
            .averageWeeklyUsage(45)
            .build());

        automaticReplenishmentStoreRepository.save(AutomaticReplenishmentStore.builder()
            .automaticReplenishment(automaticReplenishment)
            .storeId(7858)
            .minimumStock(5)
            .usageCategory(UsageCategory.MEDIUM)
            .averageWeeklyUsage(45)
            .build());

        automaticReplenishmentStoreRepository.save(AutomaticReplenishmentStore.builder()
            .automaticReplenishment(automaticReplenishment)
            .storeId(7859)
            .usageCategory(UsageCategory.HIGH)
            .averageWeeklyUsage(45)
            .build());

        automaticReplenishmentStoreRepository.save(AutomaticReplenishmentStore.builder()
            .automaticReplenishment(automaticReplenishment)
            .storeId(7863)
            .minimumStock(0)
            .usageCategory(UsageCategory.MEDIUM)
            .averageWeeklyUsage(45)
            .build());

        String updatedBasketFile = "src/test/resources/responses/basket/updated.json";
        stubFor(put(urlEqualTo("/mockShipping/v1/basket/7800"))
            .withRequestBody(matchingJsonPath("$.items.601404", equalTo("7")))
            .willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(Files.readAllBytes(Paths.get(updatedBasketFile)))));

        stubFor(put(urlEqualTo("/mockShipping/v1/basket/7817"))
            .withRequestBody(matchingJsonPath("$.items.601404", equalTo("7")))
            .willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(Files.readAllBytes(Paths.get(updatedBasketFile)))));

        stubFor(put(urlEqualTo("/mockShipping/v1/basket/7858"))
            .withRequestBody(matchingJsonPath("$.items.601404", equalTo("4")))
            .willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(Files.readAllBytes(Paths.get(updatedBasketFile)))));

        stubFor(put(urlEqualTo("/mockShipping/v1/basket/7859"))
            .withRequestBody(matchingJsonPath("$.items.601404", equalTo("50")))
            .willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(Files.readAllBytes(Paths.get(updatedBasketFile)))));


        service.executeAutomaticReplenishment();
    }

    public static void mockGetStores() throws IOException {
        stubFor(get(urlEqualTo("/mockStore/v1/store"))
            .willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(Files.readAllBytes(Paths.get("src/test/resources/responses/store/stores.json")))));
    }

    public static void mockEmptyBasket(Integer storeId) throws IOException {
        stubFor(get(urlEqualTo("/mockShipping/v1/basket/" + storeId))
            .willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(Files.readAllBytes(Paths.get("src/test/resources/responses/basket/empty.json")))));
    }

    public static void mockPendingShipment(Integer storeId) throws IOException {
        stubFor(get(urlEqualTo("/mockShipping/v1/orders/" + storeId + "/pending-shipment"))
            .willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(Files.readAllBytes(Paths.get("src/test/resources/responses/pendingshipment/" + storeId + ".json")))));
    }

    private static void mockGetDistributionKey(int id) throws IOException {
        stubFor(get(urlEqualTo("/mockShipping/v1/distribution-key/" + id))
            .willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(Files.readAllBytes(Paths.get("src/test/resources/responses/distributionkey/" + id + ".json")))));
    }

}
