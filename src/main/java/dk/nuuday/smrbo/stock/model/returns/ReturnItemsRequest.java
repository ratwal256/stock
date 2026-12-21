package dk.nuuday.smrbo.stock.model.returns;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.micrometer.common.util.StringUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Data
@Schema(description = "Request to make return item.")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReturnItemsRequest implements Serializable {
    private ItemReturnEnums.ReturnEquipmentType equipmentType;
    private ItemReturnEnums.ReturnReason returnReason;
    private ItemReturnEnums.ReturnType returnType;
    private ItemReturnEnums.ReturnStatus returnStatus;
    @Schema(description = "Store id.", example = "7878", requiredMode = REQUIRED)
    private Integer storeId;
    @Schema(description = "Reference number of the request at Order level.", example = "bfa63a1d-e492-4d0b-990a-0aa18eb547c2")
    private String reference;
    @Schema(description = "Root reference number of the request at Order level.", example = "bfa63a1d-e492-4d0b-990a-0aa18eb547c2")
    private String rootReference;
    @Schema(description = "List of items that need be return from stock.")
    private List<Item> items;
    @Schema(description = "Callback URL where updates on the return will be sent.", example = "https://netcracker-dummy-dev.smrbo.np-nuuazure.dk/v1")
    private String callbackURL;
    @Schema(description = "Optional warehouse id.", example = "1")
    private Integer warehouseId;
    @Schema(description = "Optional customer name.", example = "John Doe")
    private String customerName;
    @Schema(description = "Optional customer email id.", example = "nuuday@nuuday.com")
    private String customerEmailId;
    @Schema(description = "Customer Subscriber Id to from CIM", example = "67893215")
    private String subscriberId;
    @Schema(description = "Customer Address")
    private Address address;
    @Schema(description = "Label Type", example = "PDF")
    private String labelType;
    @Schema(description = "QR Code Type", example = "PNG")
    @JsonProperty("QRCodeType")
    private String QRCodeType;

    @AssertTrue(message = "WarehouseId is required when returnType is SHIPMENT_TO_WAREHOUSE")
    @Valid
    @JsonIgnore
    private boolean isWarehouseIdRequired() {
        return returnType != ItemReturnEnums.ReturnType.SHIPMENT_TO_WAREHOUSE || warehouseId != null;
    }

    @AssertTrue(message = "StoreId is required when returnType is STORE_RETURN")
    @Valid
    @JsonIgnore
    private boolean isStoreIdRequired() {
        return returnType != ItemReturnEnums.ReturnType.STORE_RETURN || storeId != null;
    }

    @AssertTrue(message = "Address is required when returnType is SHIPMENT_TO_WAREHOUSE and equipmentType RENTED")
    @Valid
    @JsonIgnore
    private boolean isAddressRequired() {
        return returnType != ItemReturnEnums.ReturnType.SHIPMENT_TO_WAREHOUSE || equipmentType != ItemReturnEnums.ReturnEquipmentType.RENTED || address != null;
    }

    @AssertTrue(message = "LabelType is required when returnType is SHIPMENT_TO_WAREHOUSE and equipmentType RENTED")
    @Valid
    @JsonIgnore
    private boolean isLabelTypeRequired() {
        return returnType != ItemReturnEnums.ReturnType.SHIPMENT_TO_WAREHOUSE || equipmentType != ItemReturnEnums.ReturnEquipmentType.RENTED || !StringUtils.isBlank(labelType);
    }

    @AssertTrue(message = "QRCodeType is required when returnType is SHIPMENT_TO_WAREHOUSE and equipmentType RENTED")
    @Valid
    @JsonIgnore
    private boolean isQRCodeTypeRequired() {
        return returnType != ItemReturnEnums.ReturnType.SHIPMENT_TO_WAREHOUSE || equipmentType != ItemReturnEnums.ReturnEquipmentType.RENTED || !StringUtils.isBlank(QRCodeType);
    }

    @AssertTrue(message = "SubscriberId is required when returnType is SHIPMENT_TO_WAREHOUSE and equipmentType RENTED")
    @Valid
    @JsonIgnore
    private boolean isSubscriberIdRequired() {
        return returnType != ItemReturnEnums.ReturnType.SHIPMENT_TO_WAREHOUSE || equipmentType != ItemReturnEnums.ReturnEquipmentType.RENTED || !StringUtils.isBlank(subscriberId);
    }

    @AssertTrue(message = "CustomerName is required when returnType is SHIPMENT_TO_WAREHOUSE and equipmentType RENTED")
    @Valid
    @JsonIgnore
    private boolean isCustomerNameRequired() {
        return returnType != ItemReturnEnums.ReturnType.SHIPMENT_TO_WAREHOUSE || equipmentType != ItemReturnEnums.ReturnEquipmentType.RENTED || !StringUtils.isBlank(customerName);
    }

    @AssertTrue(message = "Either rootReference or reference is required")
    @Valid
    @JsonIgnore
    private boolean isReferenceRequired() {
        return !StringUtils.isBlank(rootReference) || !StringUtils.isBlank(reference);
    }
}
