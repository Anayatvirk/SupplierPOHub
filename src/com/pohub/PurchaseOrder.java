package com.pohub;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A purchase order raised on a supplier. All rules of the order life cycle live in this class. */
public class PurchaseOrder {

    // The four states: Draft -> Approved -> Partially Received -> Completed
    public static final String DRAFT = "DRAFT";
    public static final String APPROVED = "APPROVED";
    public static final String PARTIALLY_RECEIVED = "PARTIALLY_RECEIVED";
    public static final String COMPLETED = "COMPLETED";

    private int poId;                                   // 0 until saved
    private final String supplierId;
    private final LocalDate orderDate;
    private final LocalDate expectedDate;
    private String status;

    private final List<OrderItem> items = new ArrayList<>();            // items in the order they were added
    private final Map<String, OrderItem> itemMap = new HashMap<>();     // product name -> item (fast lookup)
    private final List<Delivery> deliveries = new ArrayList<>();

    /** New orders always start as a Draft. */
    public PurchaseOrder(String supplierId, LocalDate orderDate, LocalDate expectedDate) {
        this(0, supplierId, orderDate, expectedDate, DRAFT);
    }

    /** Also used when an order is rebuilt from the database. */
    public PurchaseOrder(int poId, String supplierId, LocalDate orderDate, LocalDate expectedDate, String status) {
        this.poId = poId;
        this.supplierId = supplierId;
        this.orderDate = orderDate;
        this.expectedDate = expectedDate;
        this.status = status;
    }

    // ------------------------------------------------------------ state helpers

    /** An order is "open" while goods are still expected against it. */
    public static boolean isOpen(String status) {
        return APPROVED.equals(status) || PARTIALLY_RECEIVED.equals(status);
    }

    /** Readable text, e.g. PARTIALLY_RECEIVED -> Partially Received. */
    public static String label(String status) {
        switch (status) {
            case DRAFT:
                return "Draft";
            case APPROVED:
                return "Approved";
            case PARTIALLY_RECEIVED:
                return "Partially Received";
            case COMPLETED:
                return "Completed";
            default:
                return status;
        }
    }

    public static String[] allStatuses() {
        return new String[]{DRAFT, APPROVED, PARTIALLY_RECEIVED, COMPLETED};
    }

    // ------------------------------------------------------------ building the order

    private static String key(String productName) {
        return productName.trim().toLowerCase();
    }

    /** Adds an item. Only allowed while the order is a Draft; a product can appear only once. */
    public void addItem(OrderItem item) throws HubException {
        if (!status.equals(DRAFT)) {
            throw new HubException.InvalidStatus("Items can only be added to a Draft order.");
        }
        if (itemMap.containsKey(key(item.getProductName()))) {
            throw new HubException.InvalidInput("Product '" + item.getProductName() + "' is already in this order.");
        }
        restoreItem(item);
    }

    /** Adds an item without checks (used when loading from the database). */
    public void restoreItem(OrderItem item) {
        items.add(item);
        itemMap.put(key(item.getProductName()), item);
    }

    public void restoreDelivery(Delivery delivery) {
        deliveries.add(delivery);
    }

    // ------------------------------------------------------------ life cycle

    /** Draft -> Approved. */
    public void approve() throws HubException.InvalidStatus {
        if (!status.equals(DRAFT)) {
            throw new HubException.InvalidStatus(
                    "Only a Draft order can be approved. PO-" + poId + " is " + label(status) + ".");
        }
        if (items.isEmpty()) {
            throw new HubException.InvalidStatus("An order without items cannot be approved.");
        }
        status = APPROVED;
    }

    /**
     * Records an actual delivery. Excess quantity is rejected; otherwise the received quantity grows
     * and the order becomes Partially Received or Completed.
     */
    public Delivery recordDelivery(String productName, int qty, LocalDate date) throws HubException {
        if (!isOpen(status)) {
            throw new HubException.InvalidStatus(
                    "Cannot receive goods for PO-" + poId + " because it is " + label(status) + ".");
        }
        OrderItem item = itemMap.get(key(productName));                  // HashMap lookup
        if (item == null) {
            throw new HubException.InvalidInput("Product '" + productName + "' is not part of PO-" + poId + ".");
        }
        if (qty <= 0) {
            throw new HubException.InvalidInput("Received quantity must be greater than zero.");
        }
        if (date.isBefore(orderDate)) {
            throw new HubException.InvalidInput("Delivery date cannot be before the order date (" + orderDate + ").");
        }
        if (date.isAfter(LocalDate.now())) {
            throw new HubException.InvalidInput("Delivery date cannot be in the future.");
        }

        item.addReceived(qty);                                           // throws ExcessQuantity
        Delivery delivery = new Delivery(0, poId, item.getItemId(), item.getProductName(), qty, date);
        deliveries.add(delivery);
        status = (getOutstandingQty() == 0) ? COMPLETED : PARTIALLY_RECEIVED;
        return delivery;
    }

    // ------------------------------------------------------------ calculations (Stream API)

    public double getTotalAmount() {
        return items.stream().mapToDouble(OrderItem::getLineTotal).sum();
    }

    public double getReceivedValue() {
        return items.stream().mapToDouble(OrderItem::getReceivedValue).sum();
    }

    public double getOutstandingValue() {
        return items.stream().mapToDouble(OrderItem::getOutstandingValue).sum();
    }

    public int getOrderedQty() {
        return items.stream().mapToInt(OrderItem::getOrderedQty).sum();
    }

    public int getReceivedQty() {
        return items.stream().mapToInt(OrderItem::getReceivedQty).sum();
    }

    /** Outstanding balance in units = ordered quantity - received quantity. */
    public int getOutstandingQty() {
        return getOrderedQty() - getReceivedQty();
    }

    public boolean isOpen() {
        return isOpen(status);
    }

    /** Delayed = goods are still expected and the expected date has passed. */
    public boolean isDelayed() {
        return isOpen() && expectedDate.isBefore(LocalDate.now());
    }

    public long getDaysLate() {
        return isDelayed() ? LocalDate.now().toEpochDay() - expectedDate.toEpochDay() : 0;
    }

    // ------------------------------------------------------------ getters

    public int getPoId() {
        return poId;
    }

    public void setPoId(int poId) {
        this.poId = poId;
    }

    public String getSupplierId() {
        return supplierId;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public LocalDate getExpectedDate() {
        return expectedDate;
    }

    public String getStatus() {
        return status;
    }

    public OrderItem findItem(String productName) {
        return itemMap.get(key(productName));
    }

    public List<OrderItem> getItems() {
        return new ArrayList<>(items);
    }

    public List<Delivery> getDeliveries() {
        return new ArrayList<>(deliveries);
    }

    @Override
    public String toString() {
        return "PO-" + poId + " | " + supplierId + " | " + label(status);
    }
}
