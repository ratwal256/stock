package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.stock.entities.EanOverride;
import dk.nuuday.smrbo.stock.repositories.EanOverrideRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@ActiveProfiles("unittest")
@EnableTestcontainers
class EanOverrideControllerTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private EanOverrideRepository eanOverrideRepository;

    @AfterEach
    void beforeTests() {
        eanOverrideRepository.deleteAll();
    }

    @Test
    @DisplayName("Return empty response")
    void testGetEmptyResponse() {
        var emptyResponse = template.getForEntity("/v1/ean-override/7350111355159", EanOverride.class);
        assertThat(emptyResponse.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Return response")
    void testResponse() {
        eanOverrideRepository.save(EanOverride.builder()
            .ean("7350111355159")
            .itemNumber("123456789")
            .build());

        var emptyResponse = template.getForEntity("/v1/ean-override/7350111355159", EanOverride.class);
        assertThat(emptyResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        EanOverride body = emptyResponse.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getItemNumber()).isEqualTo("123456789");
        assertThat(body.getEan()).isEqualTo("7350111355159");
    }

    @Test
    @DisplayName("Create override")
    void testCreateOverride() {

        var createResponse = template.postForEntity("/v1/ean-override/7350111355159/1234567", null, EanOverride.class);
        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        EanOverride createBody = createResponse.getBody();
        assertThat(createBody).isNotNull();
        assertThat(createBody.getItemNumber()).isEqualTo("1234567");
        assertThat(createBody.getEan()).isEqualTo("7350111355159");

        var duplicateResponse = template.postForEntity("/v1/ean-override/7350111355159/1234567", null, EanOverride.class);
        assertThat(duplicateResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        var response = template.getForEntity("/v1/ean-override/7350111355159", EanOverride.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        EanOverride getBody = response.getBody();
        assertThat(getBody).isNotNull();
        assertThat(getBody.getItemNumber()).isEqualTo("1234567");
        assertThat(getBody.getEan()).isEqualTo("7350111355159");
    }

    @Test
    @DisplayName("Delete override")
    void testDelete() {
        eanOverrideRepository.save(EanOverride.builder()
            .ean("7350111355159")
            .itemNumber("123456789")
            .build());

        var deleteSuccess = template.exchange("/v1/ean-override/7350111355159", HttpMethod.DELETE, null, EanOverride.class);
        assertThat(deleteSuccess.getStatusCode()).isEqualTo(HttpStatus.OK);
        EanOverride body = deleteSuccess.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getItemNumber()).isEqualTo("123456789");
        assertThat(body.getEan()).isEqualTo("7350111355159");

        var deleteFailure = template.exchange("/v1/ean-override/7350111355159", HttpMethod.DELETE, null, EanOverride.class);
        assertThat(deleteFailure.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
