package dk.nuuday.smrbo.stock.entities;

import dk.nuuday.smrbo.stock.model.item.AssortmentStatus;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import dk.nuuday.smrbo.stock.model.item.ItemReturnToType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Table(name = "item_details")
@Builder
@Entity
@NoArgsConstructor
@AllArgsConstructor
@EntityListeners(AuditingEntityListener.class)
public class ItemDetail implements Serializable {
    @Id
    @Column(nullable = false)
    private String itemNumber;
    private String itemGroup;
    private String imageUrl;
    private String description;
    private String manufacturer;
    private String ean;
    private String ean2;
    private String itemGroupDescription;
    private String productType;
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private AssortmentStatus assortmentStatus = AssortmentStatus.UNDER_INTRO;
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private ItemDetailType itemSerialType = ItemDetailType.NONE;
    private LocalDateTime estimatedDeliveryDate;
    private Boolean automaticReplenishment;
    private Boolean backOrderAllow;
    private Boolean manualReplenishmentAllowed;
    private BigDecimal costPrice;
    private String replacesItemNumber;
    private String replacedByItemNumber;
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private ItemReturnToType itemReturnTo = ItemReturnToType.Logistikcenteret;
    @Builder.Default
    private Boolean backOrderAlwaysAllow = Boolean.FALSE;
    private Integer backOrderMaxCount;
    private Integer backOrderReserveCount;
    private LocalDate backOrderFromDate;
    private LocalDate backOrderToDate;
    private String comment;
    private String preBackOrderDeliveryOption;

    @CreatedDate
    private LocalDateTime createdAt;
    @LastModifiedDate
    private LocalDateTime lastModifiedAt;

    @Transient
    public boolean isBackOrderActive() {
        final var today = LocalDate.now();
        return Boolean.TRUE.equals(backOrderAllow) &&
               backOrderFromDate != null &&
               backOrderToDate != null &&

               (backOrderFromDate.isBefore(today) ||
                backOrderFromDate.isEqual(today) &&
                backOrderToDate.isAfter(today) ||
                backOrderToDate.isEqual(today));
    }
}
