package dk.nuuday.smrbo.stock.model.item;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Information about serial details of item.")
public class SerialDetail implements Serializable {
    @Schema(description = "Information about Item detail type.", example = "IMEI", requiredMode = REQUIRED)
    private ItemDetailType type;
    @Schema(description = "Information about Item detail value.", example = "352986116114619", requiredMode = REQUIRED)
    private String value;
}
