package dk.nuuday.smrbo.stock.model.item;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ItemGroups {

    private String itemGroup;

    private String description;
}
