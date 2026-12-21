package dk.nuuday.smrbo.stock.entities;

import com.fasterxml.jackson.annotation.JsonBackReference;
import dk.nuuday.smrbo.stock.model.replenisment.ItemGroupStoreUsageCategoryId;
import dk.nuuday.smrbo.stock.model.replenisment.UsageCategory;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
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

@Entity
@Table(name = "item_group_store_usage_category")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@EntityListeners(AuditingEntityListener.class)
@IdClass(ItemGroupStoreUsageCategoryId.class)
public class ItemGroupStoreUsageCategory implements Serializable {

    @ManyToOne
    @JoinColumn(name = "item_group")
    @Id
    @JsonBackReference
    private ItemGroup itemGroup;
    @Id
    private Integer storeId;

    @Enumerated(EnumType.STRING)
    private UsageCategory usageCategory;

    @CreatedBy
    private String createdBy;
    @LastModifiedBy
    private String updatedBy;
    @CreatedDate
    private LocalDateTime createdAt;
    @LastModifiedDate
    private LocalDateTime updatedAt;
}
