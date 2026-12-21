package dk.nuuday.smrbo.stock.utils;

import dk.nuuday.smrbo.stock.model.stock.ItemDetailResponse;
import dk.nuuday.smrbo.stock.model.stock.StockItemDetailResponse;
import dk.nuuday.smrbo.stock.model.stock.StockItemEventResponse;
import org.apache.parquet.example.data.Group;
import org.apache.parquet.example.data.simple.SimpleGroup;
import org.apache.parquet.schema.MessageType;
import dk.nuuday.smrbo.stock.model.stock.StockItemResponse;
import org.apache.parquet.example.data.simple.SimpleGroupFactory;
import org.apache.parquet.io.api.Binary;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Component
public class GroupConverter {

    private static final LocalDateTime EPOCH = LocalDateTime.of(1970, 1, 1, 0, 0);
    private static final int DECIMAL_BYTES = 16;
    private static final int DECIMAL_SCALE = 2;

    public Group convertStockItemDetailToGroup(StockItemDetailResponse row, MessageType schema) {
        Group group = new SimpleGroup(schema);
        group.add("id", row.getId());
        if (row.getStockItemId() != null) {
            group.add("stock_item_id", row.getStockItemId());
        }
        group.add("detail", row.getDetail().name());
        group.add("value", row.getValue());
        addTimestampMicros(group, "created_at", row.getCreatedAt());
        addTimestampMicros(group, "updated_at", row.getUpdatedAt());
        return group;
    }

    public Group convertStockItemToGroup(final StockItemResponse stockItem, final MessageType schema) {
        final var groupFactory = new SimpleGroupFactory(schema);

        final var group = groupFactory.newGroup()
            .append("id", stockItem.getId())
            .append("item_number", stockItem.getItemNumber())
            .append("store_id", stockItem.getStoreId())
            .append("location", stockItem.getLocation().toString())
            .append("status", stockItem.getStatus().toString())
            .append("added", toMicros(stockItem.getAdded()))
            .append("cost_price", toDecimalBinary(stockItem.getCostPrice()))
            .append("current_value", toDecimalBinary(stockItem.getCurrentValue()))
            .append("created_at", toMicros(stockItem.getCreatedAt()))
            .append("updated_at", toMicros(stockItem.getUpdatedAt()));

        if (stockItem.getRemoved() != null) {
            group.append("removed", toMicros(stockItem.getRemoved()));
        }

        if (stockItem.getFinancialCurrentValue() != null) {
            group.append("financial_current_value", toDecimalBinary(stockItem.getFinancialCurrentValue()));
        }

        if (stockItem.getShipmentReference() != null) {
            group.append("shipment_reference", stockItem.getShipmentReference());
        }

        return group;
    }

    private static long toMicros(final LocalDateTime timestamp) {
        return ChronoUnit.MICROS.between(EPOCH, timestamp);
    }

    private static Binary toDecimalBinary(final BigDecimal value) {
        final byte[] unscaled = value.setScale(DECIMAL_SCALE, RoundingMode.HALF_UP).unscaledValue().toByteArray();
        final byte[] fixed = new byte[DECIMAL_BYTES];
        Arrays.fill(fixed, (byte) (value.signum() < 0 ? 0xFF : 0x00)); // sign extension
        System.arraycopy(unscaled, 0, fixed, DECIMAL_BYTES - unscaled.length, unscaled.length);
        return Binary.fromConstantByteArray(fixed);
    }

    private static void addTimestampMicros(Group group, String field, LocalDateTime timestamp) {
        if (timestamp != null) {
            group.add(field, ChronoUnit.MICROS.between(EPOCH, timestamp));
        }
    }

    public Group convertItemDetailToGroup(final ItemDetailResponse itemDetail, final MessageType schema) {
        final var group = new SimpleGroupFactory(schema).newGroup()
            .append("item_number", itemDetail.getItemNumber());

        addText(group, "item_group", itemDetail.getItemGroup());
        addText(group, "image_url", itemDetail.getImageUrl());
        addText(group, "description", itemDetail.getDescription());
        addText(group, "manufacturer", itemDetail.getManufacturer());
        addText(group, "ean", itemDetail.getEan());
        addText(group, "ean2", itemDetail.getEan2());
        addText(group, "item_group_description", itemDetail.getItemGroupDescription());
        addText(group, "product_type", itemDetail.getProductType());
        addText(group, "assortment_status", itemDetail.getAssortmentStatus());
        addText(group, "item_serial_type", itemDetail.getItemSerialType());
        addTimestamp(group, "estimated_delivery_date", itemDetail.getEstimatedDeliveryDate());
        addBoolean(group, "automatic_replenishment", itemDetail.getAutomaticReplenishment());
        addBoolean(group, "back_order_allow", itemDetail.getBackOrderAllow());
        addBoolean(group, "manual_replenishment_allowed", itemDetail.getManualReplenishmentAllowed());
        addMoney(group, "cost_price", itemDetail.getCostPrice());
        addText(group, "replaces_item_number", itemDetail.getReplacesItemNumber());
        addText(group, "replaced_by_item_number", itemDetail.getReplacedByItemNumber());
        addText(group, "item_return_to", itemDetail.getItemReturnTo());
        addBoolean(group, "back_order_always_allow", itemDetail.getBackOrderAlwaysAllow());
        addInteger(group, "back_order_max_count", itemDetail.getBackOrderMaxCount());
        addInteger(group, "back_order_reserve_count", itemDetail.getBackOrderReserveCount());
        addDate(group, "back_order_from_date", itemDetail.getBackOrderFromDate());
        addDate(group, "back_order_to_date", itemDetail.getBackOrderToDate());
        addText(group, "comment", itemDetail.getComment());
        addText(group, "pre_back_order_delivery_option", itemDetail.getPreBackOrderDeliveryOption());
        addTimestamp(group, "created_at", itemDetail.getCreatedAt());
        addTimestamp(group, "last_modified_at", itemDetail.getLastModifiedAt());

        return group;
    }

    private static void addText(final Group group, final String field, final Object value) {
        if (value != null) {
            group.add(field, value.toString());   // works for Strings and enums
        }
    }

    private static void addBoolean(final Group group, final String field, final Boolean value) {
        if (value != null) {
            group.add(field, value);
        }
    }

    private static void addInteger(final Group group, final String field, final Integer value) {
        if (value != null) {
            group.add(field, value);
        }
    }

    private static void addDate(final Group group, final String field, final LocalDate value) {
        if (value != null) {
            group.add(field, (int) value.toEpochDay());   // Parquet DATE = days since 1970-01-01
        }
    }

    private static void addTimestamp(final Group group, final String field, final LocalDateTime value) {
        if (value != null) {
            group.add(field, toMicros(value));
        }
    }

    private static void addMoney(final Group group, final String field, final BigDecimal value) {
        if (value != null) {
            group.add(field, toDecimalBinary(value));
        }
    }


    public Group convertStockItemEventToGroup(final StockItemEventResponse stockItemEvent, final MessageType schema) {

        final var groupFactory = new SimpleGroupFactory(schema);

        var group = groupFactory.newGroup()
            .append("id", stockItemEvent.getId())
            .append("event", stockItemEvent.getEvent().toString());

        if (stockItemEvent.getStockItemId() != null) {
            group.append("stock_item_id", stockItemEvent.getStockItemId());
        }
        if (stockItemEvent.getStoreId() != null) {
            group.append("store_id", stockItemEvent.getStoreId());
        }
        if (stockItemEvent.getKey() != null) {
            group.append("key", stockItemEvent.getKey().toString());
        }
        if (stockItemEvent.getValue() != null) {
            group.append("value", stockItemEvent.getValue());
        }
        if (stockItemEvent.getSecondaryKey() != null) {
            group.append("secondary_key", stockItemEvent.getSecondaryKey().toString());
        }
        if (stockItemEvent.getSecondaryValue() != null) {
            group.append("secondary_value", stockItemEvent.getSecondaryValue());
        }
        if (stockItemEvent.getTertiaryKey() != null) {
            group.append("tertiary_key", stockItemEvent.getTertiaryKey().toString());
        }
        if (stockItemEvent.getTertiaryValue() != null) {
            group.append("tertiary_value", stockItemEvent.getTertiaryValue());
        }
        if (stockItemEvent.getFromStatus() != null) {
            group.append("from_status", stockItemEvent.getFromStatus().toString());
        }
        if (stockItemEvent.getToStatus() != null) {
            group.append("to_status", stockItemEvent.getToStatus().toString());
        }
        if (stockItemEvent.getCreatedBy() != null) {
            group.append("created_by", stockItemEvent.getCreatedBy());
        }
        if (stockItemEvent.getCreatedAt() != null) {
            group.append("created_at", stockItemEvent.getCreatedAt().toInstant(ZoneOffset.UTC).toEpochMilli());
        }
        if (stockItemEvent.getUpdatedAt() != null) {
            group.append("updated_at", stockItemEvent.getUpdatedAt().toInstant(ZoneOffset.UTC).toEpochMilli());
        }

        return group;
    }
}
