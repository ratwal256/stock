package dk.nuuday.smrbo.stock.model.stock;

import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemReturnToType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
@NoArgsConstructor
public class ItemDetailResponse {

    private String itemNumber;
    private String itemGroup;
    private String imageUrl;
    private String description;
    private String manufacturer;
    private String ean;
    private String ean2;
    private String itemGroupDescription;
    private String productType;
    private AssortmentStatus assortmentStatus;
    private ItemDetailType itemSerialType;
    private LocalDateTime estimatedDeliveryDate;
    private Boolean automaticReplenishment;
    private Boolean backOrderAllow;
    private Boolean manualReplenishmentAllowed;
    private BigDecimal costPrice;
    private String replacesItemNumber;
    private String replacedByItemNumber;
    private ItemReturnToType itemReturnTo;
    private Boolean backOrderAlwaysAllow;
    private Integer backOrderMaxCount;
    private Integer backOrderReserveCount;
    private LocalDate backOrderFromDate;
    private LocalDate backOrderToDate;
    private String comment;
    private String preBackOrderDeliveryOption;
    private LocalDateTime createdAt;
    private LocalDateTime lastModifiedAt;
}
