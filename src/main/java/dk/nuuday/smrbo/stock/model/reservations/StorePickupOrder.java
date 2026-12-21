package dk.nuuday.smrbo.stock.model.reservations;

import dk.nuuday.smrbo.stock.model.item.ShipmentItemStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StorePickupOrder implements Serializable {
    @Schema(description = "The order id", example = "b1d33ea5-5971-4452-80c1-0a3b4247cd86", requiredMode = REQUIRED)
    private String orderId;
    @Schema(description = "The orders status", example = "CREATED", requiredMode = REQUIRED)
    private ShipmentItemStatus status;
    @Schema(description = "The customer name", example = "John Doe", requiredMode = REQUIRED)
    private String customerName;
    @Schema(description = "The customer mobile number", example = "12345678", requiredMode = REQUIRED)
    private String customerMobileNumber;
    @Schema(description = "The customer email", example = "johndoe@domain.tld")
    private String customerEmail;
    @Schema(description = "The order date", example = "2022-03-02 23:00:01", requiredMode = REQUIRED)
    private LocalDateTime orderDate;
    @Schema(description = "The order updated date", example = "2022-03-02 23:00:01", requiredMode = NOT_REQUIRED)
    private LocalDateTime updatedDate;
    @Schema(description = "The cancelled date", example = "2022-03-02 23:00:01", requiredMode = NOT_REQUIRED)
    private LocalDateTime cancelledDate;
    @Schema(description = "The store id", example = "7878", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "The store name", example = "YouSee Fisketorvet", requiredMode = REQUIRED)
    private String storeName;
    @Schema(description = "Total number of items in order", example = "3", requiredMode = REQUIRED)
    private Integer totalItemCount;
    @Schema(description = "Total number of items that are in stock", example = "3", requiredMode = REQUIRED)
    private Integer totalInStockCount;
    @Schema(description = "Total number of items that have already been scanned", example = "1", requiredMode = REQUIRED)
    private Integer totalScannedCount;
    @Schema(description = "The items in the order", requiredMode = REQUIRED)
    @Builder.Default
    private List<StorePickupOrderItem> items = new ArrayList<>();
    @Schema(description = "Quote Number", example = "12345")
    private String quoteNumber;
}
