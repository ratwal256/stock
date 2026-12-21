package dk.nuuday.smrbo.stock.entities;

import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.inventory.InventoryItemCategory;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "inventory_status_items")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@EntityListeners(AuditingEntityListener.class)
public class InventoryStatusItem implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "inventory_status_items_id_seq")
    @SequenceGenerator(name = "inventory_status_items_id_seq", sequenceName = "inventory_status_items_id_seq", allocationSize = 1)
    private Long id;
    @ManyToOne
    @JoinColumn(name = "inventory_status_id")
    private InventoryStatus inventoryStatus;
    @Column(nullable = false)
    private String itemNumber;
    @Column(nullable = false)
    private Integer quantity;
    @Column(nullable = false)
    private Integer countedQuantity;
    @Column(nullable = false)
    private Integer adjustedQuantity;
    @Enumerated(EnumType.STRING)
    private StatusType adjustmentStatus;
    @Enumerated(EnumType.STRING)
    private StatusType adjustedFromStatus;
    private BigDecimal costDifference;
    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private ItemDetailType serialType;
    private String serialValue;
    private boolean serialValueAdjusted;
    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private InventoryItemCategory category;
    private String comment;
    @LastModifiedBy
    private String updatedBy;
    @LastModifiedDate
    private LocalDateTime updatedAt;
}
