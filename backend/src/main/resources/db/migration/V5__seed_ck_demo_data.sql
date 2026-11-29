-- Migration V5: Seed compliant demo accounts and stationery sample data for 17-table schema
-- Demo password for admin01, sales01, warehouse01 is Demo@123 (BCrypt hash only, no plaintext stored)

INSERT INTO users (username, password_hash, full_name, `role`, status, must_change_password, auth_version, row_version, created_at, updated_at)
SELECT 'admin01', '$2a$12$8tjmihdOyEQ.fC/7kIZqeepsTbJnX3h8NGGoOvYzlJE/w0QnCf7Q6',
       'Nguyễn Văn An', 'MANAGER', 'ACTIVE', FALSE, 0, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM users WHERE LOWER(username) = 'admin01');

INSERT INTO users (username, password_hash, full_name, `role`, status, must_change_password, auth_version, row_version, created_at, updated_at)
SELECT 'sales01', '$2a$12$8tjmihdOyEQ.fC/7kIZqeepsTbJnX3h8NGGoOvYzlJE/w0QnCf7Q6',
       'Trần Thị Bình', 'SALES', 'ACTIVE', FALSE, 0, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM users WHERE LOWER(username) = 'sales01');

INSERT INTO users (username, password_hash, full_name, `role`, status, must_change_password, auth_version, row_version, created_at, updated_at)
SELECT 'warehouse01', '$2a$12$8tjmihdOyEQ.fC/7kIZqeepsTbJnX3h8NGGoOvYzlJE/w0QnCf7Q6',
       'Phạm Quốc Huy', 'WAREHOUSE', 'ACTIVE', FALSE, 0, 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM users WHERE LOWER(username) = 'warehouse01');

-- Categories
INSERT INTO categories (name, status, row_version, created_at, updated_at)
SELECT 'Bút viết', 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE LOWER(name) = LOWER('Bút viết'));

INSERT INTO categories (name, status, row_version, created_at, updated_at)
SELECT 'Vở', 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE LOWER(name) = LOWER('Vở'));

INSERT INTO categories (name, status, row_version, created_at, updated_at)
SELECT 'Giấy', 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE LOWER(name) = LOWER('Giấy'));

INSERT INTO categories (name, status, row_version, created_at, updated_at)
SELECT 'Dụng cụ học tập', 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE LOWER(name) = LOWER('Dụng cụ học tập'));

INSERT INTO categories (name, status, row_version, created_at, updated_at)
SELECT 'Vật tư khác', 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE LOWER(name) = LOWER('Vật tư khác'));

-- Suppliers
INSERT INTO suppliers (code, name, phone, email, status, row_version, created_at, updated_at)
SELECT 'NCC001', 'Công ty CP Tập đoàn Thiên Long', '0283750555', 'contact@thienlong.vn', 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM suppliers WHERE LOWER(code) = 'ncc001');

INSERT INTO suppliers (code, name, phone, email, status, row_version, created_at, updated_at)
SELECT 'NCC002', 'Công ty CP Văn phòng phẩm Hồng Hà', '0243652425', 'info@vpphongha.com.vn', 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM suppliers WHERE LOWER(code) = 'ncc002');

INSERT INTO suppliers (code, name, phone, email, status, row_version, created_at, updated_at)
SELECT 'NCC003', 'Nhà phân phối Giấy Double A', '0283910123', 'sales@doublea.vn', 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM suppliers WHERE LOWER(code) = 'ncc003');

-- Products (initialized with stock_quantity = 0, stock_version = 0; stock added via confirmed seed receipt below)
INSERT INTO products (category_id, code, name, unit, sale_price, stock_quantity, stock_version, status, row_version, created_at, updated_at)
SELECT c.id, 'SP001', 'Bút bi Thiên Long TL-027', 'Cây', 6000, 0, 0, 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM categories c
WHERE LOWER(c.name) = LOWER('Bút viết')
  AND NOT EXISTS (SELECT 1 FROM products WHERE LOWER(code) = 'sp001')
LIMIT 1;

INSERT INTO products (category_id, code, name, unit, sale_price, stock_quantity, stock_version, status, row_version, created_at, updated_at)
SELECT c.id, 'SP002', 'Vở ô ly 96 trang', 'Quyển', 12000, 0, 0, 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM categories c
WHERE LOWER(c.name) = LOWER('Vở')
  AND NOT EXISTS (SELECT 1 FROM products WHERE LOWER(code) = 'sp002')
LIMIT 1;

INSERT INTO products (category_id, code, name, unit, sale_price, stock_quantity, stock_version, status, row_version, created_at, updated_at)
SELECT c.id, 'SP003', 'Giấy A4 Double A (70gsm)', 'Ram', 65000, 0, 0, 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM categories c
WHERE LOWER(c.name) = LOWER('Giấy')
  AND NOT EXISTS (SELECT 1 FROM products WHERE LOWER(code) = 'sp003')
LIMIT 1;

INSERT INTO products (category_id, code, name, unit, sale_price, stock_quantity, stock_version, status, row_version, created_at, updated_at)
SELECT c.id, 'SP004', 'Bút chì 2B', 'Cây', 4000, 0, 0, 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM categories c
WHERE LOWER(c.name) = LOWER('Bút viết')
  AND NOT EXISTS (SELECT 1 FROM products WHERE LOWER(code) = 'sp004')
LIMIT 1;

INSERT INTO products (category_id, code, name, unit, sale_price, stock_quantity, stock_version, status, row_version, created_at, updated_at)
SELECT c.id, 'SP005', 'Thước kẻ 20 cm', 'Cây', 7000, 0, 0, 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM categories c
WHERE LOWER(c.name) = LOWER('Dụng cụ học tập')
  AND NOT EXISTS (SELECT 1 FROM products WHERE LOWER(code) = 'sp005')
LIMIT 1;

INSERT INTO products (category_id, code, name, unit, sale_price, stock_quantity, stock_version, status, row_version, created_at, updated_at)
SELECT c.id, 'SP006', 'Hồ dán Stick 8g', 'Thỏi', 8000, 0, 0, 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM categories c
WHERE LOWER(c.name) = LOWER('Vật tư khác')
  AND NOT EXISTS (SELECT 1 FROM products WHERE LOWER(code) = 'sp006')
LIMIT 1;

-- Seed initial stock consistently via a CONFIRMED purchase receipt + operation_request + stock_movements
INSERT INTO purchase_receipts (receipt_code, supplier_id, created_by, confirmed_by, total_amount, status, row_version, created_at, updated_at, confirmed_at)
SELECT 'PNK-SEED-001', s.id, u.id, u.id, 1345000, 'CONFIRMED', 1, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM suppliers s, users u
WHERE s.code = 'NCC001' AND u.username = 'warehouse01'
  AND NOT EXISTS (SELECT 1 FROM purchase_receipts WHERE receipt_code = 'PNK-SEED-001')
LIMIT 1;

INSERT INTO purchase_receipt_items (receipt_id, product_id, product_code, product_name, unit, quantity, unit_cost)
SELECT pr.id, p.id, p.code, p.name, p.unit, 120, 4500
FROM purchase_receipts pr, products p
WHERE pr.receipt_code = 'PNK-SEED-001' AND p.code = 'SP001'
  AND NOT EXISTS (SELECT 1 FROM purchase_receipt_items pri WHERE pri.receipt_id = pr.id AND pri.product_id = p.id);

INSERT INTO purchase_receipt_items (receipt_id, product_id, product_code, product_name, unit, quantity, unit_cost)
SELECT pr.id, p.id, p.code, p.name, p.unit, 5, 9000
FROM purchase_receipts pr, products p
WHERE pr.receipt_code = 'PNK-SEED-001' AND p.code = 'SP002'
  AND NOT EXISTS (SELECT 1 FROM purchase_receipt_items pri WHERE pri.receipt_id = pr.id AND pri.product_id = p.id);

INSERT INTO purchase_receipt_items (receipt_id, product_id, product_code, product_name, unit, quantity, unit_cost)
SELECT pr.id, p.id, p.code, p.name, p.unit, 8, 55000
FROM purchase_receipts pr, products p
WHERE pr.receipt_code = 'PNK-SEED-001' AND p.code = 'SP003'
  AND NOT EXISTS (SELECT 1 FROM purchase_receipt_items pri WHERE pri.receipt_id = pr.id AND pri.product_id = p.id);

INSERT INTO purchase_receipt_items (receipt_id, product_id, product_code, product_name, unit, quantity, unit_cost)
SELECT pr.id, p.id, p.code, p.name, p.unit, 40, 5000
FROM purchase_receipts pr, products p
WHERE pr.receipt_code = 'PNK-SEED-001' AND p.code = 'SP005'
  AND NOT EXISTS (SELECT 1 FROM purchase_receipt_items pri WHERE pri.receipt_id = pr.id AND pri.product_id = p.id);

INSERT INTO purchase_receipt_items (receipt_id, product_id, product_code, product_name, unit, quantity, unit_cost)
SELECT pr.id, p.id, p.code, p.name, p.unit, 20, 6000
FROM purchase_receipts pr, products p
WHERE pr.receipt_code = 'PNK-SEED-001' AND p.code = 'SP006'
  AND NOT EXISTS (SELECT 1 FROM purchase_receipt_items pri WHERE pri.receipt_id = pr.id AND pri.product_id = p.id);

INSERT INTO operation_requests (id, operation_type, actor_id, receipt_id, payload_hash, status, created_at, updated_at, completed_at)
SELECT '00000000-0000-4000-8000-000000000001', 'RECEIPT_CONFIRM', u.id, pr.id,
       SHA2('PNK-SEED-001', 256), 'SUCCEEDED', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM users u, purchase_receipts pr
WHERE u.username = 'warehouse01' AND pr.receipt_code = 'PNK-SEED-001'
  AND NOT EXISTS (SELECT 1 FROM operation_requests WHERE id = '00000000-0000-4000-8000-000000000001');

INSERT INTO stock_movements (product_id, operation_request_id, movement_type, stock_before, quantity_change, stock_after, stock_version_after, receipt_item_id, reason, performed_by, created_at)
SELECT pri.product_id, '00000000-0000-4000-8000-000000000001', 'IMPORT', p.stock_quantity, pri.quantity, p.stock_quantity + pri.quantity, p.stock_version + 1, pri.id,
       'Nhập kho khởi tạo theo phiếu PNK-SEED-001', pr.confirmed_by, UTC_TIMESTAMP(6)
FROM purchase_receipt_items pri
JOIN purchase_receipts pr ON pr.id = pri.receipt_id
JOIN products p ON p.id = pri.product_id
WHERE pr.receipt_code = 'PNK-SEED-001'
  AND NOT EXISTS (SELECT 1 FROM stock_movements sm WHERE sm.receipt_item_id = pri.id);

UPDATE products p
JOIN purchase_receipt_items pri ON pri.product_id = p.id
JOIN purchase_receipts pr ON pr.id = pri.receipt_id
SET p.stock_quantity = p.stock_quantity + pri.quantity,
    p.stock_version = p.stock_version + 1,
    p.updated_at = UTC_TIMESTAMP(6)
WHERE pr.receipt_code = 'PNK-SEED-001'
  AND p.stock_version = 0;

-- Sample Customer
INSERT INTO customers (full_name, phone, normalized_phone, email, row_version, created_at, updated_at)
SELECT 'Nguyễn Minh Tâm', '0909123456', '0909123456', 'tam.nguyen@example.com', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM customers WHERE normalized_phone = '0909123456');
