package dk.nuuday.smrbo.stock.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import dk.nuuday.smrbo.stock.model.inventory.InventoryStatusType;
import dk.nuuday.smrbo.stock.model.inventory.Status;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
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
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "inventory_status")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@EntityListeners(AuditingEntityListener.class)
public class InventoryStatus implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "inventory_status_id_seq")
    @SequenceGenerator(name = "inventory_status_id_seq", sequenceName = "inventory_status_id_seq", allocationSize = 1)
    private Long id;
    @Column(nullable = false)
    private Integer storeId;
    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private InventoryStatusType statusType;
    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Status status;
    @Column(nullable = false)
    @CreatedDate
    private LocalDateTime createdAt;
    @Column(nullable = false)
    @CreatedBy
    private String createdBy;
    private String notes;

    @JsonIgnore
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "inventory_status_item_groups")
    @Fetch(FetchMode.SUBSELECT)
    @Column(name = "item_group")
    private List<String> itemGroups;

    @JsonIgnore
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "inventory_status_item_numbers")
    @Fetch(FetchMode.SUBSELECT)
    @Column(name = "item_number")
    private List<String> itemNumbers;

    @JsonIgnore
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "inventory_status_users")
    @Fetch(FetchMode.SUBSELECT)
    @Column(name = "userid")
    private List<String> users;
}
