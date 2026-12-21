package dk.nuuday.smrbo.stock.model.inventory;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@NoArgsConstructor(force = true)
@AllArgsConstructor
public class ItemGroupSummary implements Serializable {
    @Schema(description = "The item group", requiredMode = REQUIRED)
    private String itemGroup;
    @Schema(description = "Description of the group", requiredMode = REQUIRED)
    private String description;
    @Schema(description = "The number of items in the group", requiredMode = REQUIRED)
    private long count;
}
