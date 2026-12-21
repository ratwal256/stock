package dk.nuuday.smrbo.stock.model.returns;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

@Data
@Schema(description = "Address of the customer.")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Address implements Serializable {

    @Schema(description = "Name of the customer", example = "John Doe")
    private String name;
    @Schema(description = "City value", example = "København SV")
    private String city;
    @Schema(description = "Postal value", example = "2450")
    private String postalCode;
    @Schema(description = "Street portion of the address.", example = "[\"Teglholmsgade 11, st. tv, Tune\"]")
    private List<String> streets;
    @Schema(description = "Country code", example = "DK")
    @Builder.Default
    private String countryCode = "DK";
}
