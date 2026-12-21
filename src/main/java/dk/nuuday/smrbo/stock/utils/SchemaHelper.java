package dk.nuuday.smrbo.stock.utils;

import org.apache.parquet.schema.LogicalTypeAnnotation;
import org.apache.parquet.schema.LogicalTypeAnnotation.TimeUnit;
import org.apache.parquet.schema.MessageType;
import org.apache.parquet.schema.Types;
import org.springframework.stereotype.Component;

import static org.apache.parquet.schema.PrimitiveType.PrimitiveTypeName.BINARY;
import static org.apache.parquet.schema.PrimitiveType.PrimitiveTypeName.INT64;
import static org.apache.parquet.schema.PrimitiveType.PrimitiveTypeName.FIXED_LEN_BYTE_ARRAY;
import static org.apache.parquet.schema.PrimitiveType.PrimitiveTypeName.INT32;
import static org.apache.parquet.schema.PrimitiveType.PrimitiveTypeName.BOOLEAN;

@Component
public class SchemaHelper {

    private static final int DECIMAL_BYTES = 16;
    private static final int DECIMAL_PRECISION = 38;
    private static final int DECIMAL_SCALE = 2;

    public MessageType buildStockItemDetailsSchemaForAtlas() {
        return Types.buildMessage()
            .required(INT64).named("id")
            .optional(INT64).named("stock_item_id")
            .required(BINARY).as(LogicalTypeAnnotation.stringType()).named("detail")
            .required(BINARY).as(LogicalTypeAnnotation.stringType()).named("value")
            .optional(INT64).as(LogicalTypeAnnotation.timestampType(false, TimeUnit.MICROS)).named("created_at")
            .optional(INT64).as(LogicalTypeAnnotation.timestampType(false, TimeUnit.MICROS)).named("updated_at")
            .named("stock_item_details");
    }

    public MessageType buildStockItemsSchemaForAtlas() {
        return Types.buildMessage()
            .required(INT64).named("id")
            .required(BINARY).as(LogicalTypeAnnotation.stringType()).named("item_number")
            .required(INT32).named("store_id")
            .required(BINARY).as(LogicalTypeAnnotation.stringType()).named("location")
            .required(BINARY).as(LogicalTypeAnnotation.stringType()).named("status")
            .required(INT64).as(LogicalTypeAnnotation.timestampType(false, TimeUnit.MICROS)).named("added")
            .optional(INT64).as(LogicalTypeAnnotation.timestampType(false, TimeUnit.MICROS)).named("removed")
            .required(FIXED_LEN_BYTE_ARRAY).length(DECIMAL_BYTES)
            .as(LogicalTypeAnnotation.decimalType(DECIMAL_SCALE, DECIMAL_PRECISION)).named("cost_price")
            .required(FIXED_LEN_BYTE_ARRAY).length(DECIMAL_BYTES)
            .as(LogicalTypeAnnotation.decimalType(DECIMAL_SCALE, DECIMAL_PRECISION)).named("current_value")
            .required(INT64).as(LogicalTypeAnnotation.timestampType(false, TimeUnit.MICROS)).named("created_at")
            .required(INT64).as(LogicalTypeAnnotation.timestampType(false, TimeUnit.MICROS)).named("updated_at")
            .optional(FIXED_LEN_BYTE_ARRAY).length(DECIMAL_BYTES)
            .as(LogicalTypeAnnotation.decimalType(DECIMAL_SCALE, DECIMAL_PRECISION)).named("financial_current_value")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("shipment_reference")
            .named("stock_items");
    }

    public MessageType buildItemDetailsSchemaForAtlas() {
        return Types.buildMessage()
            .required(BINARY).as(LogicalTypeAnnotation.stringType()).named("item_number")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("item_group")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("image_url")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("description")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("manufacturer")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("ean")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("ean2")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("item_group_description")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("product_type")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("assortment_status")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("item_serial_type")
            .optional(INT64).as(LogicalTypeAnnotation.timestampType(false, TimeUnit.MICROS)).named("estimated_delivery_date")
            .optional(BOOLEAN).named("automatic_replenishment")
            .optional(BOOLEAN).named("back_order_allow")
            .optional(BOOLEAN).named("manual_replenishment_allowed")
            .optional(FIXED_LEN_BYTE_ARRAY).length(DECIMAL_BYTES)
            .as(LogicalTypeAnnotation.decimalType(DECIMAL_SCALE, DECIMAL_PRECISION)).named("cost_price")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("replaces_item_number")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("replaced_by_item_number")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("item_return_to")
            .optional(BOOLEAN).named("back_order_always_allow")
            .optional(INT32).named("back_order_max_count")
            .optional(INT32).named("back_order_reserve_count")
            .optional(INT32).as(LogicalTypeAnnotation.dateType()).named("back_order_from_date")
            .optional(INT32).as(LogicalTypeAnnotation.dateType()).named("back_order_to_date")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("comment")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("pre_back_order_delivery_option")
            .optional(INT64).as(LogicalTypeAnnotation.timestampType(false, TimeUnit.MICROS)).named("created_at")
            .optional(INT64).as(LogicalTypeAnnotation.timestampType(false, TimeUnit.MICROS)).named("last_modified_at")
            .named("item_details");
    }

    public MessageType buildStockItemEventsSchemaForAtlas() {
        return Types.buildMessage()
            .required(INT64).named("id")
            .optional(INT64).named("stock_item_id")
            .optional(INT32).named("store_id")
            .required(BINARY).as(LogicalTypeAnnotation.stringType()).named("event")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("key")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("value")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("secondary_key")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("secondary_value")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("tertiary_key")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("tertiary_value")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("from_status")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("to_status")
            .optional(BINARY).as(LogicalTypeAnnotation.stringType()).named("created_by")
            .optional(INT64).as(LogicalTypeAnnotation.timestampType(false, TimeUnit.MILLIS)).named("created_at")
            .optional(INT64).as(LogicalTypeAnnotation.timestampType(false, TimeUnit.MILLIS)).named("updated_at")
            .named("StockItemEventRawAtlas");
    }
}
