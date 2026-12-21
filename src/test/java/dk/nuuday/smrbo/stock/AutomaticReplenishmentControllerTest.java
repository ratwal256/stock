package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.stock.entities.AutomaticReplenishment;
import dk.nuuday.smrbo.stock.entities.AutomaticReplenishmentStore;
import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentDetails;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentStoreDetails;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentStoreUpdate;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentUpdate;
import dk.nuuday.smrbo.stock.model.replenisment.AutomaticReplenishmentUpdateResponse;
import dk.nuuday.smrbo.stock.model.replenisment.MinimumStockLevelsResponse;
import dk.nuuday.smrbo.stock.model.replenisment.UsageCategory;
import dk.nuuday.smrbo.stock.repositories.AutomaticReplenishmentRepository;
import dk.nuuday.smrbo.stock.repositories.AutomaticReplenishmentStoreRepository;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.DayOfWeek;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
@AutoConfigureObservability
class AutomaticReplenishmentControllerTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;
    @Autowired
    private AutomaticReplenishmentStoreRepository automaticReplenishmentStoreRepository;
    @Autowired
    private AutomaticReplenishmentRepository automaticReplenishmentRepository;

    @BeforeEach
    void beforeTests() {
        itemDetailsRepository.deleteAll();
        automaticReplenishmentStoreRepository.deleteAll();
        automaticReplenishmentRepository.deleteAll();
        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("601403")
            .description("iPhone 17")
            .build());
    }

    @Test
    @DisplayName("Test endpoint to get minimum stock levels from multiple stores and items")
    void testGetMinimumStockValueForStoresAndItems() {

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("601404")
            .description("iPhone 18")
            .build());

        var automaticReplenishment = automaticReplenishmentRepository.save(AutomaticReplenishment.builder()
            .itemNumber("601404")
            .defaultMinimumStock(10)
            .defaultAutomaticAdjustment(false)
            .build());

        automaticReplenishmentStoreRepository.save(AutomaticReplenishmentStore.builder()
            .automaticReplenishment(automaticReplenishment)
            .storeId(7800)
            .minimumStock(5)
            .automaticAdjustment(true)
            .usageCategory(UsageCategory.LOW)
            .averageWeeklyUsage(7)
            .build());

        var response = template.getForEntity("/v1/automatic-replenishment?itemNumbers=601404&storeIds=7800", MinimumStockLevelsResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getMinimumStockLevels()).hasSize(1);
        assertThat(response.getBody().getMinimumStockLevels().get(0).getItemNumber()).isEqualTo("601404");
        assertThat(response.getBody().getMinimumStockLevels().get(0).getStoreId()).isEqualTo(7800);
        assertThat(response.getBody().getMinimumStockLevels().get(0).getMinimum()).isEqualTo(5);
    }

    @Test
    void testGetAutomaticReplenishment() throws IOException {
        mockGetStores();

        var response = template.getForEntity("/v1/automatic-replenishment/601403", AutomaticReplenishmentDetails.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getItemNumber()).isEqualTo("601403");
        assertThat(response.getBody().getDefaultMinimumStock()).isZero();
        assertThat(response.getBody().isDefaultAutomaticAdjustment()).isFalse();

        assertThat(response.getBody().getStores().get(UsageCategory.LOW)).hasSize(42);
        assertThat(response.getBody().getStores().get(UsageCategory.LOW).get(0).getStoreId()).isEqualTo(7800);
        assertThat(response.getBody().getStores().get(UsageCategory.LOW).get(0).getStoreName()).isEqualTo("IRMA Shadow");
        assertThat(response.getBody().getStores().get(UsageCategory.LOW).get(0).getMinimumStock()).isNull();
        assertThat(response.getBody().getStores().get(UsageCategory.LOW).get(0).getAutomaticAdjustment()).isNull();
        assertThat(response.getBody().getStores().get(UsageCategory.LOW).get(0).getAverageWeeklyUsage()).isZero();
    }

    @Test
    void testGetAutomaticReplenishmentWithUsageAdjustment() throws IOException {
        mockGetStores();
        mockGetDistributionKey(11);

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("601404")
            .description("iPhone 18")
            .build());

        var automaticReplenishment = automaticReplenishmentRepository.save(AutomaticReplenishment.builder()
            .itemNumber("601404")
            .defaultMinimumStock(10)
            .defaultAutomaticAdjustment(false)
            .distributionKeyId(11L)
            .build());

        automaticReplenishmentStoreRepository.save(AutomaticReplenishmentStore.builder()
            .automaticReplenishment(automaticReplenishment)
            .storeId(7800)
            .minimumStock(5)
            .automaticAdjustment(true)
            .usageCategory(UsageCategory.LOW)
            .averageWeeklyUsage(7)
            .build());

        var response = template.getForEntity("/v1/automatic-replenishment/601404", AutomaticReplenishmentDetails.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getItemNumber()).isEqualTo("601404");
        assertThat(response.getBody().getDefaultMinimumStock()).isEqualTo(10);
        assertThat(response.getBody().isDefaultAutomaticAdjustment()).isFalse();

        assertThat(response.getBody().getStores().get(UsageCategory.LOW)).hasSize(42);
        AutomaticReplenishmentStoreDetails storeDetails = response.getBody().getStores().get(UsageCategory.LOW).get(0);
        assertThat(storeDetails.getStoreId()).isEqualTo(7800);
        assertThat(storeDetails.getStoreName()).isEqualTo("IRMA Shadow");
        assertThat(storeDetails.getMinimumStock()).isEqualTo(5);
        assertThat(storeDetails.getAutomaticAdjustment()).isTrue();
        assertThat(storeDetails.getAverageWeeklyUsage()).isEqualTo(7);
        assertThat(storeDetails.getDailyMinimumStock()).hasSize(7);
        assertThat(storeDetails.getDailyMinimumStock()).containsEntry(DayOfWeek.MONDAY, 2);
        assertThat(storeDetails.getDailyMinimumStock()).containsEntry(DayOfWeek.TUESDAY, 2);
        assertThat(storeDetails.getDailyMinimumStock()).containsEntry(DayOfWeek.WEDNESDAY, 1);
        assertThat(storeDetails.getDailyMinimumStock()).containsEntry(DayOfWeek.THURSDAY, 2);
        assertThat(storeDetails.getDailyMinimumStock()).containsEntry(DayOfWeek.FRIDAY, 0);
        assertThat(storeDetails.getDailyMinimumStock()).containsEntry(DayOfWeek.SATURDAY, 0);
        assertThat(storeDetails.getDailyMinimumStock()).containsEntry(DayOfWeek.SUNDAY, 2);
    }

    @Test
    void testUpdateAutomaticReplenishment() throws IOException {
        mockGetStores();
        mockGetDistributionKey(10);

        var response = template.getForEntity("/v1/automatic-replenishment/601403", AutomaticReplenishmentDetails.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        var automaticReplenishment = response.getBody();

        var update = new AutomaticReplenishmentUpdate();
        BeanUtils.copyProperties(automaticReplenishment, update);
        automaticReplenishment.getStores().get(UsageCategory.LOW).forEach(store -> {
            var storeUpdate = new AutomaticReplenishmentStoreUpdate();
            BeanUtils.copyProperties(store, storeUpdate);
            update.getStores().add(storeUpdate);
        });

        update.setDistributionKeyId(10L);
        update.setDefaultMinimumStock(100);
        update.setDefaultAutomaticAdjustment(true);

        var storeToUpdateOptional = update.getStores().stream().filter(store -> store.getStoreId().equals(7858)).findFirst();
        assertThat(storeToUpdateOptional).isPresent();
        var storeToUpdate = storeToUpdateOptional.get();

        storeToUpdate.setAutomaticAdjustment(true);
        storeToUpdate.setMinimumStock(50);

        var updateResponse = template.exchange("/v1/automatic-replenishment/601403", HttpMethod.PUT, new HttpEntity<>(update), AutomaticReplenishmentUpdateResponse.class);
        assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updateResponse.getBody()).isNotNull();
        AutomaticReplenishmentDetails updated = updateResponse.getBody().getAutomaticReplenishment();
        assertThat(updated).isNotNull();
        assertThat(updated.getItemNumber()).isEqualTo("601403");

        assertThat(updated.getDistributionKey().getName()).isEqualTo("iPhone 16 Pro fordeling");
        assertThat(updated.getDistributionKey().getId()).isEqualTo(10);

        assertThat(updated.getDefaultMinimumStock()).isEqualTo(100);
        assertThat(updated.isDefaultAutomaticAdjustment()).isTrue();

        var updatedStore = updateResponse.getBody().getAutomaticReplenishment().getStores().get(UsageCategory.LOW).stream().filter(store -> store.getStoreId().equals(7858)).findFirst();
        assertThat(updatedStore).isPresent();
        assertThat(updatedStore.get().getAutomaticAdjustment()).isTrue();
        assertThat(updatedStore.get().getMinimumStock()).isEqualTo(50);
    }

    public static void mockGetStores() throws IOException {
        stubFor(get(urlEqualTo("/mockStore/v1/store"))
            .willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(Files.readAllBytes(Paths.get("src/test/resources/responses/store/stores.json")))));
    }

    private static void mockGetDistributionKey(int id) throws IOException {
        stubFor(get(urlEqualTo("/mockShipping/v1/distribution-key/" + id))
            .willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(Files.readAllBytes(Paths.get("src/test/resources/responses/distributionkey/" + id + ".json")))));
    }

    @AfterEach
    void afterTests() {
        automaticReplenishmentRepository.deleteAll();
        itemDetailsRepository.deleteAll();
    }
}
