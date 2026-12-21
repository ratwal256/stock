package dk.nuuday.smrbo.stock.config;

import dk.nuuday.smrbo.stock.model.returns.Address;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@ConfigurationProperties(prefix = "return.address")
@Configuration
@Data
public class ReturnConfigProperties {
    private Address warehouse_1;
}
