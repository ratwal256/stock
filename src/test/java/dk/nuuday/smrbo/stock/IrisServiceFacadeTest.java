package dk.nuuday.smrbo.stock;


import dk.nuuday.smrbo.stock.entities.ItemDetail;
import dk.nuuday.smrbo.stock.entities.ItemGroup;
import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.ItemGroupRepository;
import dk.nuuday.smrbo.stock.services.facade.IrisServiceFacade;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWireMock(port = 0)
@EnableTestcontainers
class IrisServiceFacadeTest {

    @Autowired
    private IrisServiceFacade irisServiceFacade;

    @Autowired
    ItemGroupRepository itemGroupRepository;
    @Autowired
    private ItemDetailsRepository itemDetailsRepository;

    @BeforeEach
    public void cleanup() {
        itemGroupRepository.deleteAll();
    }
    @Test
    void testImportFromIrisProductCatalog() throws IOException {

        mockIrisProductCatalogGetItemGroup("RA09");
        mockIrisStockItems();

        var itemGroup = new ItemGroup();
        itemGroup.setItemGroup("RA09");

        var itemDetail = new ItemDetail();

        itemDetail.setItemNumber("602152");
        itemDetail.setCostPrice(BigDecimal.valueOf(100));
        itemDetail.setDescription("iPhone 14 128GB Blå");
        itemDetail.setEan("12345");
        itemDetail.setItemGroupDescription("Terminaler Apple 1");
        itemDetail.setAssortmentStatus(AssortmentStatus.UNDER_INTRO);
        itemDetail.setItemGroup("RA08");
        itemDetail.setEstimatedDeliveryDate(LocalDateTime.now());

        itemDetailsRepository.save(itemDetail);

        itemGroupRepository.save(itemGroup);
        irisServiceFacade.importFromIrisProductCatalog();
        var itemDetails = itemDetailsRepository.findAll();

        assertThat(itemDetails).hasSize(763);
        var item_detail_602152 = itemDetails.stream().filter(itemDetail1 -> itemDetail1.getItemNumber().equals("602152")).findFirst().get();
        assertThat(item_detail_602152.getCostPrice()).isEqualTo(BigDecimal.valueOf(5995));
        assertThat(item_detail_602152.getItemGroup()).isEqualTo("RA09");
        assertThat(item_detail_602152.getItemGroupDescription()).isEqualTo("Terminaler Apple");
        assertThat(item_detail_602152.getAssortmentStatus()).isEqualTo(AssortmentStatus.UNDER_INTRO);
        assertThat(item_detail_602152.getEan()).isEqualTo("194253408161");
        assertThat(item_detail_602152.getManufacturer()).isEqualTo("APPLE DISTRIBUTION I");
    }

    private void mockIrisProductCatalogGetItemGroup(final String itemGroup) throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/item-group/" + itemGroup))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/product-catalog-itemgroup-" + itemGroup + ".json"))));

    }

    private void mockIrisStockItems() throws IOException {
        stubFor(get(urlEqualTo("/mockIris/v1/stock-item"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json;charset=\"utf-8\"")
                .withBody(getResponse("src/test/resources/responses/iris/stock-items.json"))));

    }

    private String getResponse(final String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)));
    }
}
