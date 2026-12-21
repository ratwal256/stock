package dk.nuuday.smrbo.stock;

import org.springframework.boot.SpringApplication;

public class TestStockServiceApplication {
    public static void main(String[] args) {
        SpringApplication.from(StockServiceApplication::main)
            .with(TestContainersConfiguration.class).run(args);
    }
}
