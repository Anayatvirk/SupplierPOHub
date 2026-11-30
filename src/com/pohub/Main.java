package com.pohub;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Scanner;

/** Entry point and menu-driven console interface. It only reads input and prints output. */
public class Main {
    private static final Scanner in = new Scanner(System.in);
    private static HubService service;

    public static void main(String[] args) {
        System.out.println("Supplier Purchase Order Hub - connecting to MySQL database 'pohub'");
        String user = readLine("MySQL user (press Enter for root)");
        String password = readLine("MySQL password");
        Database.setLogin(user.isEmpty() ? "root" : user, password);

        try {
            service = new HubService();
        } catch (HubException e) {
            System.out.println("Cannot start the application:");
            System.out.println(e.getMessage());
            return;
        }
        runMenu();
    }

    // ------------------------------------------------------------------ main loop

    private static void runMenu() {
        boolean running = true;
        while (running) {
            System.out.println();
            System.out.println("========== SUPPLIER PURCHASE ORDER HUB ==========");
            System.out.println(" 1. Register supplier");
            System.out.println(" 2. List / search suppliers");
            System.out.println(" 3. Create purchase order (Draft)");
            System.out.println(" 4. Approve purchase order");
            System.out.println(" 5. View all purchase orders");
            System.out.println(" 6. View purchase order details");
            System.out.println(" 7. Record delivery");
            System.out.println(" 8. Reports");
            System.out.println(" 0. Exit");
            try {
                int choice = readInt("Enter choice");
                switch (choice) {
                    case 1:
                        registerSupplier();
                        break;
                    case 2:
                        listSuppliers();
                        break;
                    case 3:
                        createOrder();
                        break;
                    case 4:
                        approveOrder();
                        break;
                    case 5:
                        viewOrders();
                        break;
                    case 6:
                        viewOrderDetails();
                        break;
                    case 7:
                        recordDelivery();
                        break;
                    case 8:
                        reportsMenu();
                        break;
                    case 0:
                        running = false;
                        break;
                    default:
                        System.out.println("Please choose a number from the menu.");
                }
            } catch (HubException e) {
                System.out.println("ERROR: " + e.getMessage());
            } catch (NoSuchElementException e) {
                running = false;                       // input ended
            }
        }
        System.out.println("Goodbye.");
    }

    // ------------------------------------------------------------------ suppliers

    private static void registerSupplier() throws HubException {
        System.out.println("\n--- Register supplier ---");
        String id = readLine("Supplier ID (e.g. S001)");
        String name = readLine("Supplier name");
        String email = readLine("Email (optional)");
        String phone = readLine("Phone (optional)");
        String categories = readLine("Product categories (comma separated)");
        Supplier s = service.registerSupplier(id, name, email, phone, categories);
        System.out.println("Supplier " + s.getSupplierId() + " registered successfully.");
    }

    private static void listSuppliers() {
        String text = readLine("Search text (press Enter for all)");
        List<Supplier> list = service.searchSuppliers(text);
        System.out.println();
        System.out.printf("%-8s %-24s %-14s %-28s %s%n", "ID", "Name", "Phone", "Email", "Categories");
        System.out.println("-".repeat(100));
        for (Supplier s : list) {
            System.out.printf("%-8s %-24s %-14s %-28s %s%n", s.getSupplierId(), s.getName(), s.getPhone(),
                    s.getEmail(), s.getCategoriesText());
        }
        System.out.println(list.size() + " supplier(s).");
    }

    // ------------------------------------------------------------------ purchase orders

    private static void createOrder() throws HubException {
        System.out.println("\n--- Create purchase order ---");
        for (Supplier s : service.searchSuppliers("")) {
            System.out.println("  " + s + "   [" + s.getCategoriesText() + "]");
        }
        String supplierId = readLine("Supplier ID");
        LocalDate expected = readDate("Expected delivery date (yyyy-MM-dd)", null);

        List<OrderItem> items = new ArrayList<>();
        System.out.println("Enter the items. Leave the product name empty to finish.");
        while (true) {
            String product = readLine("  Product name");
            if (product.isEmpty()) {
                break;
            }
            try {
                int qty = readInt("  Quantity");
                double price = readDouble("  Unit price");
                items.add(new OrderItem(product, qty, price));
                System.out.println("  Item added (" + items.size() + " so far).");
            } catch (HubException.InvalidInput e) {
                System.out.println("  ERROR: " + e.getMessage() + " Item not added.");
            }
        }
        PurchaseOrder po = service.createOrder(supplierId, LocalDate.now(), expected, items);
        System.out.printf("Purchase order PO-%d created as Draft. Total amount: %,.2f%n",
                po.getPoId(), po.getTotalAmount());
    }

    private static void approveOrder() throws HubException {
        int poId = readInt("Purchase order number to approve");
        PurchaseOrder po = service.approveOrder(poId);
        System.out.println("PO-" + po.getPoId() + " approved. Goods can now be received.");
    }

    private static void viewOrders() throws HubException {
        List<PurchaseOrder> orders = service.getAllOrders();
        System.out.println();
        System.out.printf("%-7s %-9s %-12s %-12s %-19s %13s %12s%n",
                "PO No.", "Supplier", "Order Date", "Expected", "Status", "Total", "Outstanding");
        System.out.println("-".repeat(90));
        for (PurchaseOrder po : orders) {
            System.out.printf("PO-%-4d %-9s %-12s %-12s %-19s %,13.2f %12d%n", po.getPoId(), po.getSupplierId(),
                    po.getOrderDate(), po.getExpectedDate(), PurchaseOrder.label(po.getStatus()),
                    po.getTotalAmount(), po.getOutstandingQty());
        }
        System.out.println(orders.size() + " order(s).");
    }

    private static void viewOrderDetails() throws HubException {
        int poId = readInt("Purchase order number");
        printOrderDetails(service.getOrder(poId));
    }

    private static void printOrderDetails(PurchaseOrder po) {
        System.out.println();
        System.out.println("PO-" + po.getPoId() + "   Supplier: " + po.getSupplierId()
                + "   Status: " + PurchaseOrder.label(po.getStatus()));
        System.out.print("Order date: " + po.getOrderDate() + "   Expected delivery: " + po.getExpectedDate());
        System.out.println(po.isDelayed() ? "   ** DELAYED by " + po.getDaysLate() + " days **" : "");
        System.out.printf("%-24s %9s %9s %12s %10s%n", "Product", "Ordered", "Received", "Outstanding", "Unit Price");
        System.out.println("-".repeat(70));
        for (OrderItem i : po.getItems()) {
            System.out.printf("%-24s %9d %9d %12d %,10.2f%n", i.getProductName(), i.getOrderedQty(),
                    i.getReceivedQty(), i.getOutstanding(), i.getUnitPrice());
        }
        System.out.printf("Total amount: %,.2f   Outstanding quantity: %d   Outstanding value: %,.2f%n",
                po.getTotalAmount(), po.getOutstandingQty(), po.getOutstandingValue());
        System.out.println("Deliveries received:");
        if (po.getDeliveries().isEmpty()) {
            System.out.println("  (none yet)");
        }
        for (Delivery d : po.getDeliveries()) {
            System.out.printf("  %s  %-24s qty %d%n", d.getDeliveryDate(), d.getProductName(), d.getQtyReceived());
        }
    }

    // ------------------------------------------------------------------ deliveries

    private static void recordDelivery() throws HubException {
        System.out.println("\n--- Record delivery ---");
        int poId = readInt("Purchase order number");
        printOrderDetails(service.getOrder(poId));
        String product = readLine("Product received");
        int qty = readInt("Quantity received");
        LocalDate date = readDate("Delivery date (yyyy-MM-dd, Enter = today)", LocalDate.now());

        PurchaseOrder po = service.recordDelivery(poId, product, qty, date);
        System.out.println("Delivery recorded. PO-" + po.getPoId() + " status is now "
                + PurchaseOrder.label(po.getStatus()) + ".");
        System.out.printf("Outstanding balance: %d units (%,.2f)%n", po.getOutstandingQty(), po.getOutstandingValue());
    }

    // ------------------------------------------------------------------ reports

    private static void reportsMenu() throws HubException {
        System.out.println("\n--- Reports ---");
        System.out.println(" 1. Supplier-wise purchase totals");
        System.out.println(" 2. Pending deliveries");
        System.out.println(" 3. Delayed orders");
        System.out.println(" 4. Orders by status");
        int choice = readInt("Enter choice");
        System.out.println();
        switch (choice) {
            case 1:
                printSupplierTotals();
                break;
            case 2:
                printPending();
                break;
            case 3:
                printDelayed();
                break;
            case 4:
                printStatusCounts();
                break;
            default:
                System.out.println("Please choose 1-4.");
        }
    }

    private static void printSupplierTotals() throws HubException {
        System.out.println("SUPPLIER-WISE PURCHASE TOTALS (Draft orders excluded)");
        System.out.printf("%-8s %-24s %7s %15s %15s %15s%n",
                "ID", "Supplier", "Orders", "Total Ordered", "Total Received", "Outstanding");
        System.out.println("-".repeat(90));
        for (HubService.SupplierTotal t : service.supplierTotals()) {
            System.out.printf("%-8s %-24s %7d %,15.2f %,15.2f %,15.2f%n", t.supplierId, t.supplierName,
                    t.orderCount, t.totalOrdered, t.totalReceived, t.getOutstanding());
        }
    }

    private static void printPending() throws HubException {
        System.out.println("PENDING DELIVERIES (earliest expected date first)");
        System.out.printf("%-7s %-9s %-19s %-12s %12s %15s%n",
                "PO No.", "Supplier", "Status", "Expected", "Outstanding", "Outstanding Val");
        System.out.println("-".repeat(80));
        List<PurchaseOrder> list = service.pendingDeliveries();
        for (PurchaseOrder po : list) {
            System.out.printf("PO-%-4d %-9s %-19s %-12s %12d %,15.2f%n", po.getPoId(), po.getSupplierId(),
                    PurchaseOrder.label(po.getStatus()), po.getExpectedDate(), po.getOutstandingQty(),
                    po.getOutstandingValue());
        }
        System.out.println(list.size() + " pending order(s).");
    }

    private static void printDelayed() throws HubException {
        System.out.println("DELAYED ORDERS (expected date passed, goods still outstanding)");
        System.out.printf("%-7s %-9s %-19s %-12s %10s %12s%n",
                "PO No.", "Supplier", "Status", "Expected", "Days Late", "Outstanding");
        System.out.println("-".repeat(76));
        List<PurchaseOrder> list = service.delayedOrders();
        for (PurchaseOrder po : list) {
            System.out.printf("PO-%-4d %-9s %-19s %-12s %10d %12d%n", po.getPoId(), po.getSupplierId(),
                    PurchaseOrder.label(po.getStatus()), po.getExpectedDate(), po.getDaysLate(), po.getOutstandingQty());
        }
        System.out.println(list.size() + " delayed order(s).");
    }

    private static void printStatusCounts() throws HubException {
        System.out.println("ORDERS BY STATUS");
        Map<String, Long> counts = service.statusCounts();
        for (String status : PurchaseOrder.allStatuses()) {
            System.out.printf("  %-20s %d%n", PurchaseOrder.label(status), counts.get(status));
        }
    }

    // ------------------------------------------------------------------ input helpers

    private static String readLine(String prompt) {
        System.out.print(prompt + ": ");
        return in.nextLine().trim();
    }

    /** Keeps asking until a whole number is typed. */
    private static int readInt(String prompt) {
        while (true) {
            String text = readLine(prompt);
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException e) {
                System.out.println("  Please enter a whole number.");
            }
        }
    }

    private static double readDouble(String prompt) {
        while (true) {
            String text = readLine(prompt);
            try {
                return Double.parseDouble(text);
            } catch (NumberFormatException e) {
                System.out.println("  Please enter a number (e.g. 25.50).");
            }
        }
    }

    /** Keeps asking until a valid date is typed; an empty answer gives the default (if there is one). */
    private static LocalDate readDate(String prompt, LocalDate defaultValue) {
        while (true) {
            String text = readLine(prompt);
            if (text.isEmpty() && defaultValue != null) {
                return defaultValue;
            }
            try {
                return LocalDate.parse(text);
            } catch (DateTimeParseException e) {
                System.out.println("  Please enter the date as yyyy-MM-dd, e.g. 2026-12-31.");
            }
        }
    }
}
