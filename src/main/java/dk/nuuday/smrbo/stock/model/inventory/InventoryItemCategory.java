package dk.nuuday.smrbo.stock.model.inventory;

public enum InventoryItemCategory {
    TERMINALS, ACCESSORIES, RENTED_EQUIPMENT, DEMO_EQUIPMENT;

    public static InventoryItemCategory fromItemDetails(final String description, final String productType) {
        if (description != null && description.toLowerCase().contains("demo")) {
            return InventoryItemCategory.DEMO_EQUIPMENT;
        }

        return productType == null ? InventoryItemCategory.ACCESSORIES :
            switch (productType) {
                case "Terminals" -> InventoryItemCategory.TERMINALS;
                case "MBB", "ST Boxes", "Modems", "Extenders" -> InventoryItemCategory.RENTED_EQUIPMENT;
                default -> InventoryItemCategory.ACCESSORIES;
            };
    }
}
