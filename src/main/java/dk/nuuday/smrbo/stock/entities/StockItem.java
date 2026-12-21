package dk.nuuday.smrbo.stock.entities;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.stock.LocationType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "stock_items")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@EntityListeners(AuditingEntityListener.class)
public class StockItem implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "stock_items_id_seq")
    @SequenceGenerator(name = "stock_items_id_seq", sequenceName = "stock_items_id_seq", allocationSize = 1)
    private Long id;
    @Column(nullable = false)
    private String itemNumber;
    @Column(nullable = false)
    private Integer storeId;
    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private LocationType location;
    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private StatusType status;
    @Column(nullable = false)
    private LocalDateTime added;
    private LocalDateTime removed;
    @Column(nullable = false)
    private BigDecimal costPrice;
    @Column(nullable = false)
    private BigDecimal currentValue;
    @Column(nullable = false)
    @CreatedDate
    private LocalDateTime createdAt;
    @Column(nullable = false)
    @LastModifiedDate
    private LocalDateTime updatedAt;
    @OneToMany(fetch = FetchType.EAGER, mappedBy = "stockItem", cascade = CascadeType.ALL)
    @Builder.Default
    @JsonManagedReference
    private List<StockItemDetail> itemDetails = new ArrayList<>();
    @OneToMany(fetch = FetchType.EAGER, mappedBy = "stockItem", cascade = CascadeType.ALL)
    @Builder.Default
    @JsonManagedReference
    private List<StockItemEvent> itemEvents = new ArrayList<>();
    private BigDecimal financialCurrentValue;
    private String shipmentReference;
}
