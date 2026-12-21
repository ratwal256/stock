package dk.nuuday.smrbo.stock.model.returns;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
@Data
@Schema(description = "Item of the return item.")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrintOut implements Serializable {
    @Schema(description = "Label format", example = "PDF")
    private String labelFormat;
    @Schema(description = "Label encoding", example = "base64")
    private String encoding;
    @Schema(description = "Label data", example = "JVBERi0xLjQKJcfsj6...")
    private String data;
    @Schema(description = "data value (QR only)", example = "0G6CM4SBFIHSHTU3")
    private String dataValue;
    @Schema(description = "Label type", example = "PDF")
    private String type;
}
