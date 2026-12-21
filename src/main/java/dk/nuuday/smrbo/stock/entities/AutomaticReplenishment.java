package dk.nuuday.smrbo.stock.entities;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "automatic_replenishment")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@EntityListeners(AuditingEntityListener.class)
public class AutomaticReplenishment implements Serializable {
    @Id
    private String itemNumber;
    private Long distributionKeyId;

    private int defaultMinimumStock;
    private Integer highUsageMinimumStock;
    private Integer mediumUsageMinimumStock;
    private Integer lowUsageMinimumStock;

    private boolean defaultAutomaticAdjustment;
    private Boolean highUsageAutomaticAdjustment;
    private Boolean mediumUsageAutomaticAdjustment;
    private Boolean lowUsageAutomaticAdjustment;

    @OneToMany(fetch = FetchType.EAGER, mappedBy = "automaticReplenishment", cascade = CascadeType.ALL)
    @Builder.Default
    private List<AutomaticReplenishmentStore> stores = new ArrayList<>();

    @CreatedBy
    private String createdBy;
    @LastModifiedBy
    private String updatedBy;
    @CreatedDate
    private LocalDateTime createdAt;
    @LastModifiedDate
    private LocalDateTime updatedAt;
}
