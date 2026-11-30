package com.pohub;

import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Automatic test cases T1-T7 plus the three reports. Run this class as a Java Application.
 * It uses the separate database "pohub_test" (created automatically), so your real data is never touched.
 */
public class Tests {
    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "  PASS  " : "  FAIL  ") + name);
        if (ok) {
            passed++;
        } else {
            failed++;
        }
    }

    public static void main(String[] args) throws Exception {
        Scanner in = new Scanner(System.in);
        System.out.print("MySQL user (press Enter for root): ");
        String user = in.nextLine().trim();
        System.out.print("MySQL password: ");
        String password = in.nextLine().trim();
        Database.setLogin(user.isEmpty() ? "root" : user, password);
        prepareTestDatabase();

        System.out.println("Supplier Purchase Order Hub - test run");
        HubService service = new HubService();
        LocalDate today = LocalDate.now();

        // T1 duplicate supplier
        service.registerSupplier("S001", "Test Supplier", "a@b.com", "9876543210", "Steel, Hardware");
        try {
            service.registerSupplier("s001", "Other", "x@y.com", "", "Paper");
            check("T1 duplicate supplier rejected", false);
        } catch (HubException.DuplicateSupplier e) {
            check("T1 duplicate supplier rejected", true);
        }

        // T2 order total
        List<OrderItem> items = new ArrayList<>();
        items.add(new OrderItem("Bolts", 10, 50.00));
        items.add(new OrderItem("Nuts", 5, 20.00));
        PurchaseOrder po = service.createOrder("S001", today.minusDays(5), today.minusDays(1), items);
        check("T2 order total = 600.00 and status Draft",
                Math.abs(po.getTotalAmount() - 600.00) < 0.001 && po.getStatus().equals(PurchaseOrder.DRAFT));

        // T3 delivery on a draft order
        try {
            service.recordDelivery(po.getPoId(), "Bolts", 5, today);
            check("T3 delivery on Draft order rejected", false);
        } catch (HubException.InvalidStatus e) {
            check("T3 delivery on Draft order rejected", true);
        }
        service.approveOrder(po.getPoId());
        check("T3b order approved",
                service.getOrder(po.getPoId()).getStatus().equals(PurchaseOrder.APPROVED));

        // T4 excess quantity
        try {
            service.recordDelivery(po.getPoId(), "Bolts", 11, today.minusDays(2));
            check("T4 excess quantity rejected", false);
        } catch (HubException.ExcessQuantity e) {
            check("T4 excess quantity rejected (nothing saved)",
                    service.getOrder(po.getPoId()).getReceivedQty() == 0);
        }

        // T5 partial delivery
        PurchaseOrder after = service.recordDelivery(po.getPoId(), "Bolts", 6, today.minusDays(2));
        PurchaseOrder reloaded = service.getOrder(po.getPoId());
        check("T5 partial delivery -> Partially Received, outstanding 9",
                after.getStatus().equals(PurchaseOrder.PARTIALLY_RECEIVED) && reloaded.getOutstandingQty() == 9
                        && reloaded.getStatus().equals(PurchaseOrder.PARTIALLY_RECEIVED));

        // T7 reports while the order is late and open
        check("T7 order appears in delayed report", service.delayedOrders().size() == 1);
        check("T7b order appears in pending report", service.pendingDeliveries().size() == 1);

        // T6 final deliveries
        service.recordDelivery(po.getPoId(), "Bolts", 4, today.minusDays(1));
        PurchaseOrder done = service.recordDelivery(po.getPoId(), "Nuts", 5, today.minusDays(1));
        check("T6 all received -> Completed, outstanding 0",
                done.getStatus().equals(PurchaseOrder.COMPLETED) && service.getOrder(po.getPoId()).getOutstandingQty() == 0);
        check("T6b completed order leaves pending and delayed reports",
                service.pendingDeliveries().isEmpty() && service.delayedOrders().isEmpty());

        // T8 several suppliers and orders, then the reports
        prepareTestDatabase();
        HubService s2 = new HubService();
        loadScenario(s2);
        check("T8 5 orders stored", s2.getAllOrders().size() == 5);
        check("T8 supplier totals: 3 suppliers", s2.supplierTotals().size() == 3);
        check("T8 pending deliveries: 3 orders", s2.pendingDeliveries().size() == 3);
        check("T8 delayed orders: 2 orders", s2.delayedOrders().size() == 2);
        check("T8 status counts add up to 5",
                s2.statusCounts().values().stream().mapToLong(Long::longValue).sum() == 5);

        clearTables();
        System.out.println("Result: " + passed + " passed, " + failed + " failed");
    }

    /** Creates database pohub_test (copy of the table structure of pohub), points the program at it and empties it. */
    private static void prepareTestDatabase() throws Exception {
        try (Connection con = Database.getConnection(); Statement st = con.createStatement()) {
            st.executeUpdate("CREATE DATABASE IF NOT EXISTS pohub_test");
            for (String table : new String[]{"suppliers", "supplier_categories", "purchase_orders",
                    "order_items", "deliveries"}) {
                st.executeUpdate("CREATE TABLE IF NOT EXISTS pohub_test." + table + " LIKE pohub." + table);
            }
        }
        Database.setUrl(Database.getUrl().replace("/pohub?", "/pohub_test?"));
        clearTables();
    }

    private static void clearTables() throws Exception {
        try (Connection con = Database.getConnection(); Statement st = con.createStatement()) {
            for (String table : new String[]{"deliveries", "order_items", "purchase_orders",
                    "supplier_categories", "suppliers"}) {
                st.executeUpdate("DELETE FROM " + table);
            }
        }
    }

    private static List<OrderItem> items(OrderItem... array) {
        List<OrderItem> list = new ArrayList<>();
        for (OrderItem item : array) {
            list.add(item);
        }
        return list;
    }

    private static void loadScenario(HubService s) throws HubException {
        LocalDate today = LocalDate.now();
        s.registerSupplier("S001", "Apex Steel Traders", "sales@apexsteel.example", "9876543210", "Steel, Hardware");
        s.registerSupplier("S002", "GreenLeaf Packaging", "orders@greenleaf.example", "9812345678", "Packaging, Paper");
        s.registerSupplier("S003", "Nova Electricals", "contact@novaelec.example", "9988776655", "Electrical");

        int po1 = s.createOrder("S001", today.minusDays(30), today.minusDays(5),
                items(new OrderItem("Steel Bolts M8", 1000, 2.50), new OrderItem("Hex Nuts M8", 500, 1.20))).getPoId();
        s.approveOrder(po1);
        s.recordDelivery(po1, "Steel Bolts M8", 600, today.minusDays(12));           // partial and late

        int po2 = s.createOrder("S002", today.minusDays(10), today.plusDays(7),
                items(new OrderItem("Corrugated Boxes", 200, 18.00), new OrderItem("Packing Tape", 100, 35.00))).getPoId();
        s.approveOrder(po2);
        s.recordDelivery(po2, "Corrugated Boxes", 200, today.minusDays(4));
        s.recordDelivery(po2, "Packing Tape", 100, today.minusDays(3));              // completed

        int po3 = s.createOrder("S003", today.minusDays(3), today.plusDays(14),
                items(new OrderItem("LED Panel 40W", 50, 450.00))).getPoId();
        s.approveOrder(po3);                                                          // approved, not due yet

        int po4 = s.createOrder("S003", today.minusDays(20), today.minusDays(2),
                items(new OrderItem("Relay Switch 12V", 300, 35.00))).getPoId();
        s.approveOrder(po4);                                                          // approved and late

        s.createOrder("S001", today, today.plusDays(10), items(new OrderItem("Safety Gloves", 100, 75.00)));
    }
}
