package dk.nuuday.smrbo.stock;

import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItem;
import dk.nuuday.smrbo.stock.entities.StockItemDetail;
import dk.nuuday.smrbo.stock.entities.StockItemEvent;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import dk.nuuday.smrbo.stock.model.stock.StockItemDataResponse;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemDetailRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemEventRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@ActiveProfiles("unittest")
@EnableTestcontainers
class StockItemDataControllerTest {

    @Autowired
    private TestRestTemplate template;
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;
    @Autowired
    private StockItemRepository stockItemRepository;
    @Autowired
    private StockItemDetailRepository stockItemDetailRepository;
    @Autowired
    private StockItemEventRepository stockItemEventRepository;

    @BeforeEach
    void beforeTests() {
        itemDetailsRepository.deleteAll();
        stockItemDetailRepository.deleteAll();
        stockItemEventRepository.deleteAll();
        stockItemRepository.deleteAll();

        itemDetailsRepository.save(ItemDetail.builder()
            .itemNumber("602152")
            .description("iPhone 12 mini 64GB Red")
            .assortmentStatus(AssortmentStatus.ASSORTMENT)
            .build());
    }

    @Test
    @DisplayName("Get stock items")
    void testGetStockItemsDetails() {

        var stockItem = stockItemRepository.save(StockItem.builder()
            .itemNumber("602152")
            .storeId(7800)
            .status(StatusType.SELLABLE)
            .costPrice(BigDecimal.TEN)
            .currentValue(BigDecimal.ONE)
            .location(LocationType.IN_STORE)
            .added(LocalDateTime.now())
            .build());
        stockItem.setItemDetails(List.of(StockItemDetail.builder()
            .stockItem(stockItem)
            .detail(ItemDetailType.IMEI)
            .value("868017016593597")
            .build()));
        stockItem.setItemEvents(List.of(StockItemEvent.builder()
            .stockItem(stockItem)
            .event(ItemEventType.INVENTORY_COUNT_ITEM_ADDED)
            .key(ItemEventKeyType.INVENTORY_COUNT_ID)
            .value("123")
            .build()));
        stockItemRepository.save(stockItem);

        var responseEntity = template.getForEntity("/v1/stock-items?page=0&size=1000", StockItemDataResponse.class);
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getBody()).isNotNull();
        assertThat(responseEntity.getBody().getItems()).hasSize(1);
        assertThat(responseEntity.getBody().getTotalNumberOfItems()).isEqualTo(1);
        assertThat(responseEntity.getBody().getTotalNumberOfPages()).isEqualTo(1);

        var item = responseEntity.getBody().getItems().get(0);
        assertThat(item.getStockItemId()).isEqualTo(stockItem.getId());
        assertThat(item.getItemNumber()).isEqualTo(stockItem.getItemNumber());
        assertThat(item.getStoreId()).isEqualTo(stockItem.getStoreId());
        assertThat(item.getStatus()).isEqualTo(stockItem.getStatus());
        assertThat(item.getCostPrice()).isEqualByComparingTo(stockItem.getCostPrice());
        assertThat(item.getCurrentValue()).isEqualByComparingTo(stockItem.getCurrentValue());
        assertThat(item.getLocation()).isEqualTo(stockItem.getLocation());
        assertThat(item.getAdded()).isEqualToIgnoringNanos(stockItem.getAdded());
        assertThat(item.getRemoved()).isNull();
        assertThat(item.getAssortmentStatus()).isEqualTo(AssortmentStatus.ASSORTMENT);
        assertThat(item.getEventType()).isEqualTo(ItemEventType.INVENTORY_COUNT_ITEM_ADDED);
        assertThat(item.getEventValue()).isEqualTo("123");
        assertThat(item.getDetailType()).isEqualTo(ItemDetailType.IMEI);
        assertThat(item.getDetailValue()).isEqualTo("868017016593597");
    }

    @Test
    @DisplayName("Return empty response")
    void testGetEmptyResponse() {
        var emptyResponse = template.getForEntity("/v1/stock-items?page=0&size=1000", StockItemDataResponse.class);
        assertThat(emptyResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(emptyResponse.getBody()).isNotNull();
        assertThat(emptyResponse.getBody().getItems()).isEmpty();
        assertThat(emptyResponse.getBody().getTotalNumberOfItems()).isZero();
        assertThat(emptyResponse.getBody().getTotalNumberOfPages()).isZero();
    }

}
