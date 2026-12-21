package dk.nuuday.smrbo.stock.entities;

import com.fasterxml.jackson.annotation.JsonBackReference;
import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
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
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "stock_item_details")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@EntityListeners(AuditingEntityListener.class)
public class StockItemDetail implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "stock_item_details_id_seq")
    @SequenceGenerator(name = "stock_item_details_id_seq", sequenceName = "stock_item_details_id_seq", allocationSize = 1)
    private Long id;
    @ManyToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "stock_item_id")
    @JsonBackReference
    private StockItem stockItem;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ItemDetailType detail;
    @Column(nullable = false)
    private String value;
    @CreatedDate
    private LocalDateTime createdAt;
    @LastModifiedDate
    private LocalDateTime updatedAt;

    @Override
    public String toString() {
        return "StockItemDetail{" +
               "detail=" + detail +
               ", value='" + value + '\'' +
               '}';
    }
}
