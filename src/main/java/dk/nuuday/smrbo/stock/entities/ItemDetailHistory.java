package dk.nuuday.smrbo.stock.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "item_detail_history")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@EntityListeners(AuditingEntityListener.class)
public class ItemDetailHistory implements Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "item_detail_history_id_seq")
    @SequenceGenerator(name = "item_detail_history_id_seq", sequenceName = "item_detail_history_id_seq", allocationSize = 1)
    private Long id;

    private String itemNumber;

    private String property;
    private String oldValue;
    private String newValue;

    @CreatedBy
    private String updatedBy;
    @CreatedDate
    private LocalDateTime updatedAt;
}
