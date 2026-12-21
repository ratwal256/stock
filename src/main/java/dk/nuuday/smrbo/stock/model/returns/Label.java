package dk.nuuday.smrbo.stock.model.returns;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

@Data
@Schema(description = "Label of the return item.")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Label implements Serializable {
    @Schema(description = "tracking number", example = "00373501093057989045")
    private String trackingNumber;
    private List<PrintOut> printouts;
}
