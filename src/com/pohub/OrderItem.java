package com.pohub;

/** One product line of a purchase order. */
public class OrderItem {
    private int itemId;                 // 0 until the item is saved in the database
    private final String productName;
    private final double unitPrice;
    private final int orderedQty;
    private int receivedQty;

    /** Creates a new item and validates the values. */
    public OrderItem(String productName, int orderedQty, double unitPrice) throws HubException.InvalidInput {
        if (productName == null || productName.trim().isEmpty()) {
            throw new HubException.InvalidInput("Product name is required.");
        }
        if (orderedQty <= 0) {
            throw new HubException.InvalidInput("Quantity must be greater than zero.");
        }
        if (unitPrice <= 0) {
            throw new HubException.InvalidInput("Unit price must be greater than zero.");
        }
        this.productName = productName.trim();
        this.orderedQty = orderedQty;
        this.unitPrice = unitPrice;
    }

    /** Used when an item is rebuilt from the database. */
    public OrderItem(int itemId, String productName, int orderedQty, double unitPrice, int receivedQty) {
        this.itemId = itemId;
        this.productName = productName;
        this.orderedQty = orderedQty;
        this.unitPrice = unitPrice;
        this.receivedQty = receivedQty;
    }

    public int getItemId() {
        return itemId;
    }

    public void setItemId(int itemId) {
        this.itemId = itemId;
    }

    public String getProductName() {
        return productName;
    }

    public double getUnitPrice() {
        return unitPrice;
    }

    public int getOrderedQty() {
        return orderedQty;
    }

    public int getReceivedQty() {
        return receivedQty;
    }

    public int getOutstanding() {
        return orderedQty - receivedQty;
    }

    public double getLineTotal() {
        return orderedQty * unitPrice;
    }

    public double getReceivedValue() {
        return receivedQty * unitPrice;
    }

    public double getOutstandingValue() {
        return getOutstanding() * unitPrice;
    }

    /** Adds received goods; a quantity above the outstanding quantity is rejected. */
    public void addReceived(int qty) throws HubException.ExcessQuantity {
        if (qty > getOutstanding()) {
            throw new HubException.ExcessQuantity(productName, qty, getOutstanding());
        }
        receivedQty += qty;
    }
}
