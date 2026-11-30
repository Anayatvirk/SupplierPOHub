-- Supplier Purchase Order Hub : MySQL script (run once)
-- Command line:  mysql -u root -p < database.sql        (or open in MySQL Workbench and run)

CREATE DATABASE IF NOT EXISTS pohub;
USE pohub;

CREATE TABLE IF NOT EXISTS suppliers (
    supplier_id  VARCHAR(10) PRIMARY KEY,
    name         VARCHAR(80) NOT NULL,
    email        VARCHAR(80),
    phone        VARCHAR(20)
);

CREATE TABLE IF NOT EXISTS supplier_categories (
    supplier_id  VARCHAR(10) NOT NULL,
    category     VARCHAR(40) NOT NULL,
    PRIMARY KEY (supplier_id, category),
    FOREIGN KEY (supplier_id) REFERENCES suppliers(supplier_id)
);

CREATE TABLE IF NOT EXISTS purchase_orders (
    po_id         INT PRIMARY KEY AUTO_INCREMENT,
    supplier_id   VARCHAR(10) NOT NULL,
    order_date    DATE NOT NULL,
    expected_date DATE NOT NULL,
    status        VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    FOREIGN KEY (supplier_id) REFERENCES suppliers(supplier_id)
);

CREATE TABLE IF NOT EXISTS order_items (
    item_id      INT PRIMARY KEY AUTO_INCREMENT,
    po_id        INT NOT NULL,
    product_name VARCHAR(80) NOT NULL,
    unit_price   DECIMAL(10,2) NOT NULL CHECK (unit_price > 0),
    ordered_qty  INT NOT NULL CHECK (ordered_qty > 0),
    received_qty INT NOT NULL DEFAULT 0 CHECK (received_qty >= 0),
    FOREIGN KEY (po_id) REFERENCES purchase_orders(po_id)
);

CREATE TABLE IF NOT EXISTS deliveries (
    delivery_id   INT PRIMARY KEY AUTO_INCREMENT,
    po_id         INT NOT NULL,
    item_id       INT NOT NULL,
    qty_received  INT NOT NULL CHECK (qty_received > 0),
    delivery_date DATE NOT NULL,
    FOREIGN KEY (po_id) REFERENCES purchase_orders(po_id),
    FOREIGN KEY (item_id) REFERENCES order_items(item_id)
);

-- =====================================================================
-- OPTIONAL DEMO DATA (dates are relative to today).
-- Run this part only ONCE on an empty database. Delete everything below
-- this line if you want to start with no data.
-- =====================================================================
INSERT INTO suppliers VALUES
 ('S001', 'Apex Steel Traders',   'sales@apexsteel.example',  '9876543210'),
 ('S002', 'GreenLeaf Packaging',  'orders@greenleaf.example', '9812345678'),
 ('S003', 'Nova Electricals',     'contact@novaelec.example', '9988776655');

INSERT INTO supplier_categories VALUES
 ('S001', 'Steel'), ('S001', 'Hardware'),
 ('S002', 'Packaging'), ('S002', 'Paper'),
 ('S003', 'Electrical'), ('S003', 'Electronics');

INSERT INTO purchase_orders (po_id, supplier_id, order_date, expected_date, status) VALUES
 (1, 'S001', CURDATE() - INTERVAL 30 DAY, CURDATE() - INTERVAL 5 DAY,  'PARTIALLY_RECEIVED'),
 (2, 'S002', CURDATE() - INTERVAL 10 DAY, CURDATE() + INTERVAL 7 DAY,  'COMPLETED'),
 (3, 'S003', CURDATE() - INTERVAL 3 DAY,  CURDATE() + INTERVAL 14 DAY, 'APPROVED'),
 (4, 'S003', CURDATE() - INTERVAL 20 DAY, CURDATE() - INTERVAL 2 DAY,  'APPROVED'),
 (5, 'S001', CURDATE(),                   CURDATE() + INTERVAL 10 DAY, 'DRAFT');

INSERT INTO order_items (item_id, po_id, product_name, unit_price, ordered_qty, received_qty) VALUES
 (1, 1, 'Steel Bolts M8',      2.50, 1000, 600),
 (2, 1, 'Hex Nuts M8',         1.20,  500,   0),
 (3, 2, 'Corrugated Boxes',   18.00,  200, 200),
 (4, 2, 'Packing Tape',       35.00,  100, 100),
 (5, 3, 'LED Panel 40W',     450.00,   50,   0),
 (6, 3, 'Copper Wire 1.5mm', 1200.00,  20,   0),
 (7, 4, 'Relay Switch 12V',   35.00,  300,   0),
 (8, 5, 'Safety Gloves',      75.00,  100,   0);

INSERT INTO deliveries (po_id, item_id, qty_received, delivery_date) VALUES
 (1, 1, 600, CURDATE() - INTERVAL 12 DAY),
 (2, 3, 200, CURDATE() - INTERVAL 4 DAY),
 (2, 4, 100, CURDATE() - INTERVAL 3 DAY);
