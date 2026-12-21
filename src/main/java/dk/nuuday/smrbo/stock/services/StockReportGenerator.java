package dk.nuuday.smrbo.stock.services;

import dk.nuuday.smrbo.stock.model.stock.StockOverviewRow;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

@Component
@Slf4j
public class StockReportGenerator {

    private static final int BUFFER_SIZE = 1024 * 1024; // 1 MB

    public File generateStockCsv(Stream<StockOverviewRow> rowsStream, Map<Integer, String> storeNames) throws Exception {

        File file = File.createTempFile("stock_overview_report_", ".csv");

        try (BufferedWriter writer = new BufferedWriter(
            new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8),
            BUFFER_SIZE
        )) {
            writer.write("Id,Varenummer,Navn,Varegruppe,Varegruppe beskrivelse,Sortiments status," +
                "Nuværende værdi,Lokation,Status,Butik id,EAN-værdi,Butiksnavn");
            writer.newLine();

            AtomicLong rowCount = new AtomicLong();
            long startTime = System.currentTimeMillis();

            rowsStream.forEach(r -> {
                try {
                    StringBuilder sb = new StringBuilder(256);
                    sb.append(escape(r.getId())).append(',')
                        .append(escape(r.getItemNumber())).append(',')
                        .append(escape(r.getDescription())).append(',')
                        .append(escape(r.getItemGroup())).append(',')
                        .append(escape(r.getItemGroupDescription())).append(',')
                        .append(escape(r.getAssortmentStatus())).append(',')
                        .append(escape(r.getCurrentValue())).append(',')
                        .append(escape(r.getLocation())).append(',')
                        .append(escape(r.getStatus())).append(',')
                        .append(escape(r.getStoreId())).append(',')
                        .append(escape(r.getEanValue())).append(',')
                        .append(escape(storeNames.get(r.getStoreId())));


                    writer.write(sb.toString());
                    writer.newLine();

                    long n = rowCount.incrementAndGet();
                    if (n % 10_000 == 0) {
                        long now = System.currentTimeMillis();
                        log.info("Written {} rows in {} ms", n, (now - startTime));
                    }

                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });

            writer.flush();
        }

        return file;
    }

    private String escape(Object value) {
        if (value == null) return "";
        String s = value.toString();
        if (s.contains(",") || s.contains("\"")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
