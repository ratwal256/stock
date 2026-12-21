package dk.nuuday.smrbo.stock.model.item;

import dk.nuuday.smrbo.stock.entities.ItemDetail;

public interface InventoryItem {
    ItemDetail getItemDetails();

    int getInStock();
}
