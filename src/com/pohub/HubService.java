package com.pohub;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Business rules for suppliers, orders and deliveries, plus the three Stream API reports. */
public class HubService {

    /** One row of the supplier-wise purchase totals report. */
    public static class SupplierTotal {
        public final String supplierId;
        public final String supplierName;
        public final int orderCount;
        public final double totalOrdered;
        public final double totalReceived;

        public SupplierTotal(String supplierId, String supplierName, int orderCount,
                             double totalOrdered, double totalReceived) {
            this.supplierId = supplierId;
            this.supplierName = supplierName;
            this.orderCount = orderCount;
            this.totalOrdered = totalOrdered;
            this.totalReceived = totalReceived;
        }

        public double getOutstanding() {
            return totalOrdered - totalReceived;
        }
    }

    // HashMap cache: supplier id (upper case) -> supplier, for fast lookup and duplicate check
    private final Map<String, Supplier> supplierMap = new HashMap<>();

    public HubService() throws HubException {
        for (Supplier s : Database.loadSuppliers()) {
            supplierMap.put(s.getSupplierId().toUpperCase(), s);
        }
    }

    // ================================================================== suppliers (requirement 1)

    public Supplier registerSupplier(String id, String name, String email, String phone, String categoriesText)
            throws HubException {
        id = id.trim();
        name = name.trim();
        email = email.trim();
        phone = phone.trim();

        if (!id.matches("[A-Za-z0-9_-]{2,10}")) {
            throw new HubException.InvalidInput("Supplier ID must be 2-10 letters, digits, '-' or '_' (e.g. S001).");
        }
        if (name.isEmpty() || name.length() > 80) {
            throw new HubException.InvalidInput("Supplier name is required (maximum 80 characters).");
        }
        if (email.isEmpty() && phone.isEmpty()) {
            throw new HubException.InvalidInput("Enter at least one contact detail (email or phone).");
        }
        if (!email.isEmpty() && !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new HubException.InvalidInput("Email address is not valid.");
        }
        if (!phone.isEmpty() && !phone.matches("[0-9+\\- ]{7,15}")) {
            throw new HubException.InvalidInput("Phone number must have 7-15 digits (digits, +, - and spaces only).");
        }

        // Stream API: turn "Steel, Hardware" into a clean list of distinct categories
        List<String> categories = Arrays.stream(categoriesText.split(","))
                .map(String::trim)
                .filter(c -> !c.isEmpty())
                .distinct()
                .collect(Collectors.toList());
        if (categories.isEmpty()) {
            throw new HubException.InvalidInput("Enter at least one product category (comma separated).");
        }

        if (supplierMap.containsKey(id.toUpperCase())) {
            throw new HubException.DuplicateSupplier(id);
        }
        Supplier supplier = new Supplier(id, name, email, phone, categories);
        Database.saveSupplier(supplier);                         // JDBC
        supplierMap.put(id.toUpperCase(), supplier);
        return supplier;
    }

    public Supplier findSupplier(String id) {
        return supplierMap.get(id.trim().toUpperCase());
    }

    /** Case-insensitive search in ID, name, email and categories, sorted by supplier ID. */
    public List<Supplier> searchSuppliers(String text) {
        String q = text.trim().toLowerCase();
        return supplierMap.values().stream()
                .filter(s -> q.isEmpty()
                        || s.getSupplierId().toLowerCase().contains(q)
                        || s.getName().toLowerCase().contains(q)
                        || s.getEmail().toLowerCase().contains(q)
                        || s.getCategoriesText().toLowerCase().contains(q))
                .sorted((a, b) -> a.getSupplierId().compareToIgnoreCase(b.getSupplierId()))
                .collect(Collectors.toList());
    }

    // ================================================================== orders (requirements 2, 3, 4)

    /** Creates a Draft purchase order with its items. */
    public PurchaseOrder createOrder(String supplierId, LocalDate orderDate, LocalDate expectedDate,
                                     List<OrderItem> items) throws HubException {
        Supplier supplier = findSupplier(supplierId);
        if (supplier == null) {
            throw new HubException.InvalidInput("Supplier '" + supplierId.trim() + "' is not registered.");
        }
        if (orderDate.isAfter(LocalDate.now())) {
            throw new HubException.InvalidInput("Order date cannot be in the future.");
        }
        if (expectedDate.isBefore(orderDate)) {
            throw new HubException.InvalidInput("Expected delivery date cannot be before the order date.");
        }
        if (items.isEmpty()) {
            throw new HubException.InvalidInput("Add at least one item to the order.");
        }
        PurchaseOrder po = new PurchaseOrder(supplier.getSupplierId(), orderDate, expectedDate);
        for (OrderItem item : items) {
            po.addItem(new OrderItem(item.getProductName(), item.getOrderedQty(), item.getUnitPrice()));
        }
        Database.saveOrder(po);
        return po;
    }

    public PurchaseOrder approveOrder(int poId) throws HubException {
        PurchaseOrder po = Database.findOrder(poId);
        po.approve();                                            // rule check inside the order
        Database.updateStatus(poId, po.getStatus());
        return po;
    }

    /** Records a delivery; an excess quantity is rejected and nothing is saved. */
    public PurchaseOrder recordDelivery(int poId, String productName, int qty, LocalDate date) throws HubException {
        PurchaseOrder po = Database.findOrder(poId);
        Delivery delivery = po.recordDelivery(productName, qty, date);   // validates and updates the order
        Database.saveDelivery(po, delivery);                              // then saves it (one transaction)
        return po;
    }

    public PurchaseOrder getOrder(int poId) throws HubException {
        return Database.findOrder(poId);
    }

    public List<PurchaseOrder> getAllOrders() throws HubException {
        return Database.loadOrders();
    }

    // ================================================================== reports (requirement 5, Stream API)

    /** Report 1: supplier-wise purchase totals (Draft orders are not purchases yet). */
    public List<SupplierTotal> supplierTotals() throws HubException {
        Map<String, List<PurchaseOrder>> bySupplier = getAllOrders().stream()
                .filter(o -> !o.getStatus().equals(PurchaseOrder.DRAFT))
                .collect(Collectors.groupingBy(PurchaseOrder::getSupplierId));

        List<SupplierTotal> rows = new ArrayList<>();
        for (Map.Entry<String, List<PurchaseOrder>> entry : bySupplier.entrySet()) {
            List<PurchaseOrder> orders = entry.getValue();
            Supplier supplier = findSupplier(entry.getKey());
            rows.add(new SupplierTotal(entry.getKey(), supplier == null ? "(unknown)" : supplier.getName(),
                    orders.size(),
                    orders.stream().mapToDouble(PurchaseOrder::getTotalAmount).sum(),
                    orders.stream().mapToDouble(PurchaseOrder::getReceivedValue).sum()));
        }
        rows.sort(Comparator.comparingDouble((SupplierTotal t) -> t.totalOrdered).reversed());
        return rows;
    }

    /** Report 2: pending deliveries = open orders with goods still to arrive, earliest due first. */
    public List<PurchaseOrder> pendingDeliveries() throws HubException {
        return getAllOrders().stream()
                .filter(PurchaseOrder::isOpen)
                .filter(o -> o.getOutstandingQty() > 0)
                .sorted(Comparator.comparing(PurchaseOrder::getExpectedDate))
                .collect(Collectors.toList());
    }

    /** Report 3: delayed orders = open orders whose expected date has passed, most late first. */
    public List<PurchaseOrder> delayedOrders() throws HubException {
        return getAllOrders().stream()
                .filter(PurchaseOrder::isDelayed)
                .sorted(Comparator.comparingLong(PurchaseOrder::getDaysLate).reversed())
                .collect(Collectors.toList());
    }

    /** Number of orders in every state. */
    public Map<String, Long> statusCounts() throws HubException {
        Map<String, Long> counts = new HashMap<>(getAllOrders().stream()
                .collect(Collectors.groupingBy(PurchaseOrder::getStatus, Collectors.counting())));
        for (String status : PurchaseOrder.allStatuses()) {
            if (!counts.containsKey(status)) {
                counts.put(status, 0L);
            }
        }
        return counts;
    }
}
