package dk.nuuday.smrbo.stock.entities;

import com.fasterxml.jackson.annotation.JsonBackReference;
import dk.nuuday.smrbo.stock.model.StatusType;
import dk.nuuday.smrbo.stock.model.item.ItemEventKeyType;
import dk.nuuday.smrbo.stock.model.item.ItemEventType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.CascadeType;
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
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.LocalDateTime;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Entity
@Table(name = "stock_item_events")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@EntityListeners(AuditingEntityListener.class)
public class StockItemEvent implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "stock_item_events_id_seq")
    @SequenceGenerator(name = "stock_item_events_id_seq", sequenceName = "stock_item_events_id_seq", allocationSize = 1)
    @Schema(description = "Internal id of the event", requiredMode = REQUIRED)
    private Long id;
    @ManyToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "stock_item_id")
    @JsonBackReference
    private StockItem stockItem;
    private Integer storeId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ItemEventType event;
    @Enumerated(EnumType.STRING)
    private ItemEventKeyType key;
    private String value;
    @Enumerated(EnumType.STRING)
    private ItemEventKeyType secondaryKey;
    private String secondaryValue;
    @Enumerated(EnumType.STRING)
    private ItemEventKeyType tertiaryKey;
    private String tertiaryValue;
    @Enumerated(EnumType.STRING)
    private StatusType fromStatus;
    @Enumerated(EnumType.STRING)
    private StatusType toStatus;
    @CreatedBy
    private String createdBy;
    @CreatedDate
    private LocalDateTime createdAt;
    @LastModifiedDate
    private LocalDateTime updatedAt;
    private LocalDateTime exportedTimeAtlas;

}
