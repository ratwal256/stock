package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.stock.integration.DataLakeNuustockConnection;
import dk.nuuday.smrbo.stock.repositories.ItemDetailsRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemDetailRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemEventRepository;
import dk.nuuday.smrbo.stock.repositories.StockItemRepository;
import dk.nuuday.smrbo.stock.utils.GroupConverter;
import dk.nuuday.smrbo.stock.utils.GroupParquetWriterBuilder;
import dk.nuuday.smrbo.stock.utils.SchemaHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.parquet.example.data.Group;
import org.apache.parquet.hadoop.ParquetOutputFormat;
import org.apache.parquet.hadoop.example.GroupWriteSupport;
import org.springframework.data.domain.PageRequest;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
@Slf4j
@RequiredArgsConstructor
public class AtlasReportService {

    private final GroupConverter groupConverter;
    private final SchemaHelper schemaHelper;
    private final StockItemDetailRepository stockItemDetailRepository;
    private static final int STOCK_ITEMS_BATCH_SIZE = 10_000;
    private static final int STOCK_ITEM_EVENTS_BATCH_SIZE = 10_000;
    private final StockItemEventRepository stockItemEventRepository;
    private final StockItemRepository stockItemRepository;
    private final ItemDetailsRepository itemDetailsRepository;
    private final DataLakeNuustockConnection dataLakeNuustockConnection;

    public void uploadStockItemDetailsFileToAtlas() throws IOException {
        final long startTime = System.currentTimeMillis();
        log.info(">>> uploadStockItemDetailsFileToAtlas started");

        final var stockItemDetails = stockItemDetailRepository.getStockItemDetailsForAtlas();

        if (stockItemDetails.isEmpty()) {
            log.warn("stock_item_details returned no rows, skipping Parquet conversion and Atlas upload");
            return;
        }

        final var schema = schemaHelper.buildStockItemDetailsSchemaForAtlas();

        final var configuration = new Configuration();
        configuration.set(ParquetOutputFormat.WRITE_SUPPORT_CLASS, GroupWriteSupport.class.getCanonicalName());
        GroupWriteSupport.setSchema(schema, configuration);

        final var outputPath = new Path(File.createTempFile("stock_item_details_atlas", ".parquet").getAbsolutePath());

        deleteTemporaryFile(configuration, outputPath);

        log.info("Step 2/3: converting {} rows to Parquet at {}", stockItemDetails.size(), outputPath);
        final long convertStart = System.currentTimeMillis();

        final var writer = new GroupParquetWriterBuilder(outputPath)
            .withConf(configuration)
            .build();

        long written = 0;
        for (final var stockItemDetail : stockItemDetails) {
            Group group = groupConverter.convertStockItemDetailToGroup(stockItemDetail, schema);
            writer.write(group);

            if (++written % 100_000 == 0) {
                log.info("Parquet conversion progress: {}/{} rows", written, stockItemDetails.size());
            }
        }

        writer.close();

        log.info("Step 2/3 done: Parquet file is {} bytes, written in {} ms",
            new File(outputPath.toString()).length(), System.currentTimeMillis() - convertStart);

        final var formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

        String destinationFilename = LocalDateTime.now().format(formatter) + "stock_item_details.parquet";

        final long uploadStart = System.currentTimeMillis();
        dataLakeNuustockConnection.uploadFile(outputPath.toString(), destinationFilename);

        log.info("<<< File {} uploaded successfully to Atlas with {} rows in {} ms", destinationFilename, stockItemDetails.size(), System.currentTimeMillis() - startTime);
    }

    private static void deleteTemporaryFile(Configuration configuration, Path outputPath) throws IOException {
        var fileSystem = FileSystem.get(configuration);
        if (fileSystem.exists(outputPath)) {
            fileSystem.delete(outputPath, true);
        }
    }

    public void uploadStockItemsFileToAtlas() throws IOException {
        final long startTime = System.currentTimeMillis();
        log.info(">>> uploadStockItemsFileToAtlas started (batch size {})", STOCK_ITEMS_BATCH_SIZE);

        final var schema = schemaHelper.buildStockItemsSchemaForAtlas();

        final var configuration = new Configuration();
        configuration.set(ParquetOutputFormat.WRITE_SUPPORT_CLASS, GroupWriteSupport.class.getCanonicalName());
        GroupWriteSupport.setSchema(schema, configuration);

        final var outputPath = new Path(File.createTempFile("stock_items_atlas", ".parquet").getAbsolutePath());

        deleteTemporaryFile(configuration, outputPath);

        log.info("Step 1/2: reading stock_items in batches and converting to Parquet at {}", outputPath);
        final long convertStart = System.currentTimeMillis();

        final var writer = new GroupParquetWriterBuilder(outputPath)
            .withConf(configuration)
            .build();

        long totalRows = 0;
        long lastId = 0L;
        int batchNumber = 0;

        while (true) {
            final var batch = stockItemRepository.getStockItemsForAtlas(lastId, PageRequest.of(0, STOCK_ITEMS_BATCH_SIZE));
            if (batch.isEmpty()) {
                break;
            }

            for (final var stockItem : batch) {
                Group group = groupConverter.convertStockItemToGroup(stockItem, schema);
                writer.write(group);
            }

            lastId = batch.get(batch.size() - 1).getId();
            totalRows += batch.size();
            batchNumber++;

            if (batchNumber % 10 == 0) {
                log.info("Parquet conversion progress: {} rows written, last id {}", totalRows, lastId);
            }
        }

        writer.close();

        log.info("{} rows in {} batches, Parquet file is {} bytes, took {} ms",
            totalRows, batchNumber, new File(outputPath.toString()).length(), System.currentTimeMillis() - convertStart);

        if (totalRows == 0) {
            log.warn("stock_items returned no rows, skipping Atlas upload");
            deleteTemporaryFile(configuration, outputPath);
            return;
        }

        final var formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
        String destinationFilename = LocalDateTime.now().format(formatter) + "stock_items.parquet";

        log.info("Step 2/2: uploading {} to Atlas", destinationFilename);
        final long uploadStart = System.currentTimeMillis();
//        atlasPlatformConnection.uploadFileToAtlas(outputPath.toString(), destinationFilename);
        dataLakeNuustockConnection.uploadFile(outputPath.toString(), destinationFilename);
        log.info("Step 2/2 done: uploaded in {} ms", System.currentTimeMillis() - uploadStart);

        deleteTemporaryFile(configuration, outputPath);

        log.info("<<< File {} uploaded successfully to Atlas with {} rows in {} ms", destinationFilename, totalRows, System.currentTimeMillis() - startTime);
    }

    public void uploadItemDetailsFileToAtlas() throws IOException {
        final long startTime = System.currentTimeMillis();
        log.info(">>> uploadItemDetailsFileToAtlas started");

        log.info("Step 1/3: fetching item_details rows from the database");
        final var itemDetails = itemDetailsRepository.getItemDetailsForAtlas();
        log.info("Step 1/3 done: fetched {} rows in {} ms", itemDetails.size(), System.currentTimeMillis() - startTime);

        if (itemDetails.isEmpty()) {
            log.warn("item_details returned no rows, skipping Parquet conversion and Atlas upload");
            return;
        }

        final var schema = schemaHelper.buildItemDetailsSchemaForAtlas();

        final var configuration = new Configuration();
        configuration.set(ParquetOutputFormat.WRITE_SUPPORT_CLASS, GroupWriteSupport.class.getCanonicalName());
        GroupWriteSupport.setSchema(schema, configuration);

        final var outputPath = new Path(File.createTempFile("item_details_atlas", ".parquet").getAbsolutePath());

        deleteTemporaryFile(configuration, outputPath);

        log.info("converting {} rows to Parquet at {}", itemDetails.size(), outputPath);
        final long convertStart = System.currentTimeMillis();

        final var writer = new GroupParquetWriterBuilder(outputPath)
            .withConf(configuration)
            .build();

        for (final var itemDetail : itemDetails) {
            Group group = groupConverter.convertItemDetailToGroup(itemDetail, schema);
            writer.write(group);
        }

        writer.close();

        final var formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
        String destinationFilename = LocalDateTime.now().format(formatter) + "item_details.parquet";

        log.info("Step 3/3: uploading {} to Atlas", destinationFilename);
        final long uploadStart = System.currentTimeMillis();
        //atlasPlatformConnection.uploadFileToAtlas(outputPath.toString(), destinationFilename);
        dataLakeNuustockConnection.uploadFile(outputPath.toString(), destinationFilename);
        log.info("uploaded in {} ms", System.currentTimeMillis() - uploadStart);

        deleteTemporaryFile(configuration, outputPath);

        log.info("<<< File {} uploaded successfully to Atlas with {} rows in {} ms", destinationFilename, System.currentTimeMillis() - startTime);
    }

    public void uploadStockItemEventsFileToAtlas() throws IOException {
        final long startTime = System.currentTimeMillis();
        log.info(">>> uploadStockItemEventsFileToAtlas started (batch size {})", STOCK_ITEM_EVENTS_BATCH_SIZE);

        final var schema = schemaHelper.buildStockItemEventsSchemaForAtlas();

        final var configuration = new Configuration();
        configuration.set(ParquetOutputFormat.WRITE_SUPPORT_CLASS, GroupWriteSupport.class.getCanonicalName());
        GroupWriteSupport.setSchema(schema, configuration);

        final var outputPath = new Path(File.createTempFile("stock_item_events_atlas", ".parquet").getAbsolutePath());

        deleteTemporaryFile(configuration, outputPath);

        log.info("reading unexported stock_item_events in batches and converting to Parquet at {}", outputPath);
        final long convertStart = System.currentTimeMillis();

        final var writer = new GroupParquetWriterBuilder(outputPath)
            .withConf(configuration)
            .build();

        final List<Long> exportedIds = new ArrayList<>();
        long lastId = 0L;
        int batchNumber = 0;

        while (true) {
            final var batch = stockItemEventRepository.getUnexportedStockItemEventsForAtlas(lastId, PageRequest.of(0, STOCK_ITEM_EVENTS_BATCH_SIZE));
            if (batch.isEmpty()) {
                break;
            }

            for (final var stockItemEvent : batch) {
                Group group = groupConverter.convertStockItemEventToGroup(stockItemEvent, schema);
                writer.write(group);
                exportedIds.add(stockItemEvent.getId());
            }

            lastId = batch.get(batch.size() - 1).getId();
            batchNumber++;

            if (batchNumber % 10 == 0) {
                log.info("Parquet conversion progress: {} rows written, last id {}", exportedIds.size(), lastId);
            }
        }

        writer.close();

        log.info("{} rows in {} batches, Parquet file is {} bytes, took {} ms", batchNumber, new File(outputPath.toString()).length(), System.currentTimeMillis() - convertStart);

        if (exportedIds.isEmpty()) {
            log.info("No unexported stock_item_events, nothing to send to Atlas");
            deleteTemporaryFile(configuration, outputPath);
            return;
        }

        final var formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
        String destinationFilename = LocalDateTime.now().format(formatter) + "stock_item_events.parquet";

        log.info("uploading {} to Atlas", destinationFilename);
        final long uploadStart = System.currentTimeMillis();
        dataLakeNuustockConnection.uploadFile(outputPath.toString(), destinationFilename);
        log.info("uploaded in {} ms", System.currentTimeMillis() - uploadStart);

        log.info("marking {} stock_item_events as exported to Atlas", exportedIds.size());
        final var exportedTime = LocalDateTime.now();
        for (int from = 0; from < exportedIds.size(); from += STOCK_ITEM_EVENTS_BATCH_SIZE) {
            final var chunk = exportedIds.subList(from, Math.min(from + STOCK_ITEM_EVENTS_BATCH_SIZE, exportedIds.size()));
            stockItemEventRepository.markStockItemEventsAsExportedToAtlas(chunk, exportedTime);
        }

        deleteTemporaryFile(configuration, outputPath);

        log.info("<<< File {} uploaded successfully to Atlas with {} stock_item_events in {} ms",
            destinationFilename, exportedIds.size(), System.currentTimeMillis() - startTime);
    }

}
