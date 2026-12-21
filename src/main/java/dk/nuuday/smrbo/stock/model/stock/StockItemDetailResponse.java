package dk.nuuday.smrbo.stock.model.stock;

import dk.nuuday.smrbo.stock.model.item.ItemDetailType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
public class StockItemDetailResponse {

    private Long id;

    private Long stockItemId;

    private ItemDetailType detail;

    private String value;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}
