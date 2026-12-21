package dk.nuuday.smrbo.stock.integration;

import com.azure.storage.file.datalake.DataLakeDirectoryClient;
import com.azure.storage.file.datalake.DataLakeFileClient;
import com.azure.storage.file.datalake.DataLakeFileSystemClient;
import com.azure.storage.file.datalake.DataLakeServiceClient;
import dk.nuuday.smrbo.stock.config.DataLakeConfiguration;
import com.azure.storage.file.datalake.models.DataLakeStorageException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public class DataLakeNuustockConnection {

    private final DataLakeConfiguration configuration;
    private final DataLakeServiceClient dataLakeServiceClient;

    public void uploadFile(String filePath, String destinationFilename) {
        log.info("Starting upload of {}", destinationFilename);

        try {
            DataLakeFileSystemClient fileSystemClient =
                dataLakeServiceClient.getFileSystemClient(
                    configuration.getFileSystemName()
                );

            String destinationPath = configuration.getDestinationPath();

            DataLakeFileClient fileClient;

            log.info(
                "Azure Data Lake filesystem: {}",
                configuration.getFileSystemName()
            );

            if (destinationPath == null || destinationPath.isBlank()
                || destinationPath.trim().equals("/")) {
                log.info("Uploading to filesystem root");

                fileClient =
                    fileSystemClient.getFileClient(destinationFilename);

            } else {
                destinationPath = destinationPath.trim();

                destinationPath = destinationPath
                    .replaceAll("^/+", "")
                    .replaceAll("/+$", "");

                DataLakeDirectoryClient directoryClient =
                    fileSystemClient.getDirectoryClient(destinationPath);

                log.info(
                    "Azure Data Lake directory: {}",
                    directoryClient.getDirectoryUrl()
                );

                log.info("Checking destination directory existence");

                if (!directoryClient.exists()) {
                    log.info(
                        "Destination directory does not exist; creating it"
                    );
                    directoryClient.create();

                    log.info(
                        "Created directory: {}",
                        directoryClient.getDirectoryUrl()
                    );
                }

                fileClient =
                    directoryClient.getFileClient(destinationFilename);
            }

            log.info(
                "Azure Data Lake file URL: {}",
                fileClient.getFileUrl()
            );

            fileClient.deleteIfExists();

            log.info("Uploading file: {}", destinationFilename);
            fileClient.uploadFromFile(filePath, true);

            if (!fileClient.exists()) {
                throw new IllegalStateException(
                    "Upload completed but file verification failed: "
                        + destinationFilename
                );
            }

            log.info(
                "UPLOAD_SUCCESS file={} url={}",
                destinationFilename,
                fileClient.getFileUrl()
            );

        } catch (DataLakeStorageException e) {
            log.error(
                "Azure Storage error during upload. file={}, status={}, "
                    + "errorCode={}, message={}",
                destinationFilename,
                e.getStatusCode(),
                e.getErrorCode(),
                e.getMessage(),
                e
            );

            throw new RuntimeException(
                "Azure Storage rejected the request for file: "
                    + destinationFilename,
                e
            );

        } catch (Exception e) {
            log.error("UPLOAD_FAILED file={}", destinationFilename, e);

            throw new RuntimeException(
                "Failed to upload file to Azure Data Lake: "
                    + destinationFilename,
                e
            );
        }
    }
}

