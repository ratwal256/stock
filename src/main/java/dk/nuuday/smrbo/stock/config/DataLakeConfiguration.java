package dk.nuuday.smrbo.stock.config;

import com.azure.identity.DefaultAzureCredential;
import com.azure.identity.DefaultAzureCredentialBuilder;
import com.azure.storage.file.datalake.DataLakeServiceClient;
import com.azure.storage.file.datalake.DataLakeServiceClientBuilder;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataLakeConfiguration {
    @Value("${data-lake.account-name}")
    private String accountName;
    @Value("${data-lake.file-system-container}")
    @Getter
    private String fileSystemName;
    @Value("${data-lake.destination-path}")
    @Getter
    private String destinationPath;

    @Bean
    public DataLakeServiceClient getDataLakeServiceClient() {
        DefaultAzureCredential defaultCredential = new DefaultAzureCredentialBuilder().build();

        return new DataLakeServiceClientBuilder()
            .endpoint("https://" + accountName + ".dfs.core.windows.net")
            .credential(defaultCredential)
            .buildClient();
    }
}
