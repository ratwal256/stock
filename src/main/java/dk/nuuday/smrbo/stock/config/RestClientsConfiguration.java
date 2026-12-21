package dk.nuuday.smrbo.stock.config;

import dk.nuuday.smrbo.accounting.MissingEventControllerApi;
import dk.nuuday.smrbo.iris.IrisItemCatalogApi;
import dk.nuuday.smrbo.iris.IrisStockApi;
import dk.nuuday.smrbo.postnord.PostNordApi;
import dk.nuuday.smrbo.shipping.BasketApi;
import dk.nuuday.smrbo.shipping.CustomerShipmentApi;
import dk.nuuday.smrbo.shipping.DistributionKeyApi;
import dk.nuuday.smrbo.shipping.OrdersApi;
import dk.nuuday.smrbo.shipping.StoreShipmentApi;
import dk.nuuday.smrbo.store.StoreManagementApi;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.client.RestTemplate;

@Configuration
@RequiredArgsConstructor
public class RestClientsConfiguration {
    @Value("${iris.endpoint:http://smrbo-iris-service:8080}")
    private String irisEndpoint;

    @Value("${shipping.endpoint:http://smrbo-shipping-service:8080}")
    private String shippingEndpoint;

    @Value("${postnord.endpoint:http://smrbo-postnord-service:8080}")
    private String postNordEndpoint;

    @Value("${store.endpoint:http://smrbo-store-service:8080}")
    private String storeEndpoint;

    @Value("${accounting.endpoint:http://smrbo-accounting-service:8080}")
    private String accountingEndpoint;

    private final RestTemplate restTemplate;

    @Bean
    @Primary
    public MissingEventControllerApi missingEventControllerApi() { return new MissingEventControllerApi(accountingApiClient());}

    @Bean
    @Primary
    public IrisStockApi irisStockApi() {
        return new IrisStockApi(irisApiClient());
    }

    @Bean
    @Primary
    public StoreManagementApi storeManagementApi() {
        return new StoreManagementApi(storeApiClient());
    }

    @Bean
    @Primary
    public StoreShipmentApi storeShipmentApi() {
        return new StoreShipmentApi(shippingApiClient());
    }

    @Bean
    @Primary
    public CustomerShipmentApi customerShipmentApi() {
        return new CustomerShipmentApi(shippingApiClient());
    }

    @Bean
    @Primary
    public DistributionKeyApi distributionKeyApi() {
        return new DistributionKeyApi(shippingApiClient());
    }

    @Bean
    @Primary
    public BasketApi basketApi() {
        return new BasketApi(shippingApiClient());
    }

    @Bean
    @Primary
    public OrdersApi ordersApi() {
        return new OrdersApi(shippingApiClient());
    }

    @Bean
    @Primary
    public IrisItemCatalogApi irisItemCatalogApi() {
        return new IrisItemCatalogApi(irisApiClient());
    }

    @Bean
    @Primary
    public PostNordApi postNordApi() {
        return new PostNordApi(postNordApiClient());
    }

    @Bean(name = "dk.nuuday.smrbo.shipping.ApiClient")
    public dk.nuuday.smrbo.shipping.ApiClient shippingApiClient() {
        final dk.nuuday.smrbo.shipping.ApiClient apiClient = new dk.nuuday.smrbo.shipping.ApiClient(restTemplate);
        apiClient.setBasePath(shippingEndpoint);
        return apiClient;
    }

    @Bean(name = "dk.nuuday.smrbo.iris.ApiClient")
    public dk.nuuday.smrbo.iris.ApiClient irisApiClient() {
        final dk.nuuday.smrbo.iris.ApiClient apiClient = new dk.nuuday.smrbo.iris.ApiClient(restTemplate);
        apiClient.setBasePath(irisEndpoint);
        return apiClient;
    }

    @Bean(name = "dk.nuuday.smrbo.postnord.ApiClient")
    public dk.nuuday.smrbo.postnord.ApiClient postNordApiClient() {
        final dk.nuuday.smrbo.postnord.ApiClient apiClient = new dk.nuuday.smrbo.postnord.ApiClient(restTemplate);
        apiClient.setBasePath(postNordEndpoint);
        return apiClient;
    }

    @Bean(name = "dk.nuuday.smrbo.store.ApiClient")
    public dk.nuuday.smrbo.store.ApiClient storeApiClient() {
        final dk.nuuday.smrbo.store.ApiClient apiClient = new dk.nuuday.smrbo.store.ApiClient(restTemplate);
        apiClient.setBasePath(storeEndpoint);
        return apiClient;
    }

    @Bean(name = "dk.nuuday.smrbo.accounting.ApiClient")
    public dk.nuuday.smrbo.accounting.ApiClient accountingApiClient() {
        final dk.nuuday.smrbo.accounting.ApiClient apiClient = new dk.nuuday.smrbo.accounting.ApiClient(restTemplate);
        apiClient.setBasePath(accountingEndpoint);
        return apiClient;
    }
}
