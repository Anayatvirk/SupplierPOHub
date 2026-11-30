package com.pohub;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** All JDBC work: connection, and saving / loading suppliers, orders, items and deliveries (MySQL). */
public class Database {

    // ---- connection settings (the password is typed when the program starts, so it is never saved here)
    private static String url = "jdbc:mysql://localhost:3306/pohub?useSSL=false&allowPublicKeyRetrieval=true";
    private static String user = "root";
    private static String password = "";

    private Database() {
    }

    public static void setLogin(String mysqlUser, String mysqlPassword) {
        user = mysqlUser;
        password = mysqlPassword;
    }

    /** Lets the test program switch to the separate test database. */
    public static void setUrl(String newUrl) {
        url = newUrl;
    }

    public static String getUrl() {
        return url;
    }

    /** Opens a connection: DriverManager.getConnection(url, user, password). */
    public static Connection getConnection() throws HubException {
        try {
            return DriverManager.getConnection(url, user, password);
        } catch (SQLException e) {
            throw new HubException.Database("Cannot connect to MySQL: " + e.getMessage()
                    + "\nCheck that MySQL is running, that database 'pohub' exists (database.sql), "
                    + "that the MySQL driver jar is in the Build Path and that the password is correct.", e);
        }
    }

    // ================================================================== helpers

    private static int lastInsertId(Connection con) throws SQLException {
        try (Statement st = con.createStatement(); ResultSet rs = st.executeQuery("SELECT LAST_INSERT_ID()")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void rollbackQuietly(Connection con) {
        try {
            if (con != null) {
                con.rollback();
            }
        } catch (SQLException ignored) {
            // nothing more can be done
        }
    }

    private static void closeQuietly(Connection con) {
        try {
            if (con != null) {
                con.close();
            }
        } catch (SQLException ignored) {
            // nothing more can be done
        }
    }

    // ================================================================== suppliers

    /** Saves a supplier and its categories in one transaction. */
    public static void saveSupplier(Supplier s) throws HubException {
        Connection con = getConnection();
        try {
            con.setAutoCommit(false);

            try (PreparedStatement check = con.prepareStatement("SELECT 1 FROM suppliers WHERE supplier_id = ?")) {
                check.setString(1, s.getSupplierId());
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        throw new HubException.DuplicateSupplier(s.getSupplierId());
                    }
                }
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO suppliers(supplier_id, name, email, phone) VALUES (?,?,?,?)")) {
                ps.setString(1, s.getSupplierId());
                ps.setString(2, s.getName());
                ps.setString(3, s.getEmail());
                ps.setString(4, s.getPhone());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO supplier_categories(supplier_id, category) VALUES (?,?)")) {
                for (String category : s.getCategories()) {
                    ps.setString(1, s.getSupplierId());
                    ps.setString(2, category);
                    ps.executeUpdate();
                }
            }
            con.commit();
        } catch (SQLException e) {
            rollbackQuietly(con);
            throw new HubException.Database("Could not save supplier: " + e.getMessage(), e);
        } catch (HubException e) {
            rollbackQuietly(con);
            throw e;
        } finally {
            closeQuietly(con);
        }
    }

    /** Loads all suppliers (sorted by ID) together with their categories. */
    public static List<Supplier> loadSuppliers() throws HubException {
        Connection con = getConnection();
        try {
            // categories grouped in a HashMap: supplier id -> list of categories
            Map<String, List<String>> categoryMap = new HashMap<>();
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT supplier_id, category FROM supplier_categories ORDER BY category");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String id = rs.getString(1);
                    if (!categoryMap.containsKey(id)) {
                        categoryMap.put(id, new ArrayList<>());
                    }
                    categoryMap.get(id).add(rs.getString(2));
                }
            }
            List<Supplier> suppliers = new ArrayList<>();
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT supplier_id, name, email, phone FROM suppliers ORDER BY supplier_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String id = rs.getString("supplier_id");
                    List<String> cats = categoryMap.containsKey(id) ? categoryMap.get(id) : new ArrayList<>();
                    suppliers.add(new Supplier(id, rs.getString("name"), rs.getString("email"),
                            rs.getString("phone"), cats));
                }
            }
            return suppliers;
        } catch (SQLException e) {
            throw new HubException.Database("Could not load suppliers: " + e.getMessage(), e);
        } finally {
            closeQuietly(con);
        }
    }

    // ================================================================== purchase orders

    /** Saves a new order with all its items in one transaction and stores the generated IDs in the objects. */
    public static void saveOrder(PurchaseOrder po) throws HubException {
        Connection con = getConnection();
        try {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO purchase_orders(supplier_id, order_date, expected_date, status) VALUES (?,?,?,?)")) {
                ps.setString(1, po.getSupplierId());
                ps.setString(2, po.getOrderDate().toString());
                ps.setString(3, po.getExpectedDate().toString());
                ps.setString(4, po.getStatus());
                ps.executeUpdate();
                po.setPoId(lastInsertId(con));
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO order_items(po_id, product_name, unit_price, ordered_qty, received_qty) "
                            + "VALUES (?,?,?,?,?)")) {
                for (OrderItem item : po.getItems()) {
                    ps.setInt(1, po.getPoId());
                    ps.setString(2, item.getProductName());
                    ps.setDouble(3, item.getUnitPrice());
                    ps.setInt(4, item.getOrderedQty());
                    ps.setInt(5, item.getReceivedQty());
                    ps.executeUpdate();
                    item.setItemId(lastInsertId(con));
                }
            }
            con.commit();
        } catch (SQLException e) {
            rollbackQuietly(con);
            throw new HubException.Database("Could not save purchase order: " + e.getMessage(), e);
        } finally {
            closeQuietly(con);
        }
    }

    /** Loads one order by number. */
    public static PurchaseOrder findOrder(int poId) throws HubException {
        List<PurchaseOrder> found = loadOrders(Integer.valueOf(poId));
        if (found.isEmpty()) {
            throw new HubException.OrderNotFound(poId);
        }
        return found.get(0);
    }

    /** Loads all orders with their items and deliveries. */
    public static List<PurchaseOrder> loadOrders() throws HubException {
        return loadOrders(null);
    }

    /** Loads one order (poId given) or all orders (poId null) together with items and deliveries. */
    private static List<PurchaseOrder> loadOrders(Integer poId) throws HubException {
        String where = (poId != null) ? " WHERE po_id = ?" : "";
        Connection con = getConnection();
        try {
            List<PurchaseOrder> orders = new ArrayList<>();
            Map<Integer, PurchaseOrder> byId = new HashMap<>();     // order number -> order

            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT po_id, supplier_id, order_date, expected_date, status FROM purchase_orders"
                            + where + " ORDER BY po_id")) {
                if (poId != null) {
                    ps.setInt(1, poId);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        PurchaseOrder po = new PurchaseOrder(rs.getInt(1), rs.getString(2),
                                LocalDate.parse(rs.getString(3)), LocalDate.parse(rs.getString(4)), rs.getString(5));
                        orders.add(po);
                        byId.put(po.getPoId(), po);
                    }
                }
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT item_id, po_id, product_name, ordered_qty, unit_price, received_qty FROM order_items"
                            + where + " ORDER BY item_id")) {
                if (poId != null) {
                    ps.setInt(1, poId);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        PurchaseOrder po = byId.get(rs.getInt(2));
                        if (po != null) {
                            po.restoreItem(new OrderItem(rs.getInt(1), rs.getString(3), rs.getInt(4),
                                    rs.getDouble(5), rs.getInt(6)));
                        }
                    }
                }
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT d.delivery_id, d.po_id, d.item_id, i.product_name, d.qty_received, d.delivery_date "
                            + "FROM deliveries d JOIN order_items i ON d.item_id = i.item_id"
                            + (poId != null ? " WHERE d.po_id = ?" : "") + " ORDER BY d.delivery_id")) {
                if (poId != null) {
                    ps.setInt(1, poId);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        PurchaseOrder po = byId.get(rs.getInt(2));
                        if (po != null) {
                            po.restoreDelivery(new Delivery(rs.getInt(1), rs.getInt(2), rs.getInt(3),
                                    rs.getString(4), rs.getInt(5), LocalDate.parse(rs.getString(6))));
                        }
                    }
                }
            }
            return orders;
        } catch (SQLException e) {
            throw new HubException.Database("Could not load purchase orders: " + e.getMessage(), e);
        } finally {
            closeQuietly(con);
        }
    }

    public static void updateStatus(int poId, String status) throws HubException {
        Connection con = getConnection();
        try (PreparedStatement ps = con.prepareStatement("UPDATE purchase_orders SET status = ? WHERE po_id = ?")) {
            ps.setString(1, status);
            ps.setInt(2, poId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new HubException.Database("Could not update order status: " + e.getMessage(), e);
        } finally {
            closeQuietly(con);
        }
    }

    /** Saves the delivery, the new received quantity and the new status in ONE transaction. */
    public static void saveDelivery(PurchaseOrder po, Delivery delivery) throws HubException {
        OrderItem item = po.findItem(delivery.getProductName());
        Connection con = getConnection();
        try {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE order_items SET received_qty = ? WHERE item_id = ?")) {
                ps.setInt(1, item.getReceivedQty());
                ps.setInt(2, item.getItemId());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO deliveries(po_id, item_id, qty_received, delivery_date) VALUES (?,?,?,?)")) {
                ps.setInt(1, delivery.getPoId());
                ps.setInt(2, delivery.getItemId());
                ps.setInt(3, delivery.getQtyReceived());
                ps.setString(4, delivery.getDeliveryDate().toString());
                ps.executeUpdate();
                delivery.setDeliveryId(lastInsertId(con));
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE purchase_orders SET status = ? WHERE po_id = ?")) {
                ps.setString(1, po.getStatus());
                ps.setInt(2, po.getPoId());
                ps.executeUpdate();
            }
            con.commit();
        } catch (SQLException e) {
            rollbackQuietly(con);                       // undo everything if one step failed
            throw new HubException.Database("Could not save delivery: " + e.getMessage(), e);
        } finally {
            closeQuietly(con);
        }
    }
}
