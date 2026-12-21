package dk.nuuday.smrbo.stock.model.inventory;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;

@Data
@NoArgsConstructor(force = true)
@AllArgsConstructor
@Builder
public class CompleteInventoryStatusRequest implements Serializable {
    @Schema(description = "Notes about the status", requiredMode = NOT_REQUIRED)
    private String notes;
}
