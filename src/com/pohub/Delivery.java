package com.pohub;

import java.time.LocalDate;

/** A recorded delivery of goods against one item of a purchase order. */
public class Delivery {
    private int deliveryId;
    private final int poId;
    private final int itemId;
    private final String productName;
    private final int qtyReceived;
    private final LocalDate deliveryDate;

    public Delivery(int deliveryId, int poId, int itemId, String productName, int qtyReceived,
                    LocalDate deliveryDate) {
        this.deliveryId = deliveryId;
        this.poId = poId;
        this.itemId = itemId;
        this.productName = productName;
        this.qtyReceived = qtyReceived;
        this.deliveryDate = deliveryDate;
    }

    public int getDeliveryId() {
        return deliveryId;
    }

    public void setDeliveryId(int deliveryId) {
        this.deliveryId = deliveryId;
    }

    public int getPoId() {
        return poId;
    }

    public int getItemId() {
        return itemId;
    }

    public String getProductName() {
        return productName;
    }

    public int getQtyReceived() {
        return qtyReceived;
    }

    public LocalDate getDeliveryDate() {
        return deliveryDate;
    }
}
