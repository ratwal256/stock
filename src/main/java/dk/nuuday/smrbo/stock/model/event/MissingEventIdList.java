package dk.nuuday.smrbo.stock.model.event;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Information about item.")
public class MissingEventIdList implements Serializable {
    @Schema(description = "List of serial details for the item", requiredMode = REQUIRED)
    private List<Long> missingEventIds;
}
