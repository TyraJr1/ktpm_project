USE ktpm_sales_db;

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

INSERT INTO categories (name, status, row_version, created_at, updated_at)
SELECT 'Bút viết', 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE LOWER(name) = LOWER('Bút viết'));

INSERT INTO categories (name, status, row_version, created_at, updated_at)
SELECT 'Vở', 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM categories WHERE LOWER(name) = LOWER('Vở'));

INSERT INTO suppliers (code, name, phone, email, status, row_version, created_at, updated_at)
SELECT 'NCC001', 'Công ty CP Tập đoàn Thiên Long', '0283750555', 'contact@thienlong.vn', 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM suppliers WHERE LOWER(code) = 'ncc001');

INSERT INTO products (category_id, code, name, unit, sale_price, stock_quantity, stock_version, status, row_version, created_at, updated_at)
SELECT c.id, 'SP001', 'Bút bi Thiên Long TL-027', 'Cây', 6000, 0, 0, 'ACTIVE', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
FROM categories c
WHERE LOWER(c.name) = LOWER('Bút viết')
  AND NOT EXISTS (SELECT 1 FROM products WHERE LOWER(code) = 'sp001')
LIMIT 1;

INSERT INTO customers (full_name, phone, normalized_phone, email, row_version, created_at, updated_at)
SELECT 'Nguyễn Minh Tâm', '0909123456', '0909123456', 'tam.nguyen@example.com', 0, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM customers WHERE normalized_phone = '0909123456');
