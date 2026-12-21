package dk.nuuday.smrbo.stock.entities;

import dk.nuuday.smrbo.stock.model.reservation.ReservationType;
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
@Table(name = "reservation_items")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@EntityListeners(AuditingEntityListener.class)
public class ReservationItem implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "reservation_items_id_seq")
    @SequenceGenerator(name = "reservation_items_id_seq", sequenceName = "reservation_items_id_seq", allocationSize = 1)
    private Long id;
    @ManyToOne
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;
    private String itemNumber;
    private int quantity;
    @Enumerated(EnumType.STRING)
    private ReservationType reservationType;
    private Integer warehouseId;
    private Integer storeId;
    private LocalDateTime expireTime;
    private String reference;
    @CreatedDate
    private LocalDateTime createdAt;
    @LastModifiedDate
    private LocalDateTime updatedAt;
    private String outletSale;
}
