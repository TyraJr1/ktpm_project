-- Clean 17-table, 31-FK Schema matching report_KTPM_chương_1-2-3_ck.docx (Chương III Mục III)

CREATE DATABASE IF NOT EXISTS ktpm_sales_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE ktpm_sales_db;

CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(100) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(20) NULL,
    email VARCHAR(254) NULL,
    `role` VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
    auth_version BIGINT NOT NULL DEFAULT 0,
    row_version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT chk_users_role CHECK (`role` IN ('MANAGER', 'SALES', 'WAREHOUSE')),
    CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_sessions (
    id CHAR(36) NOT NULL,
    user_id BIGINT NOT NULL,
    auth_version BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NULL,
    CONSTRAINT pk_user_sessions PRIMARY KEY (id),
    CONSTRAINT fk_user_sessions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    INDEX idx_user_sessions_user_revoked (user_id, revoked_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE categories (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(150) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    row_version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_categories PRIMARY KEY (id),
    CONSTRAINT uq_categories_name UNIQUE (name),
    CONSTRAINT chk_categories_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE products (
    id BIGINT NOT NULL AUTO_INCREMENT,
    category_id BIGINT NOT NULL,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(255) NOT NULL,
    unit VARCHAR(50) NOT NULL,
    sale_price DECIMAL(18,0) NOT NULL,
    stock_quantity INT NOT NULL DEFAULT 0,
    stock_version BIGINT NOT NULL DEFAULT 0,
    image_path VARCHAR(500) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    row_version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_products PRIMARY KEY (id),
    CONSTRAINT uq_products_code UNIQUE (code),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT,
    CONSTRAINT chk_products_sale_price CHECK (sale_price >= 0),
    CONSTRAINT chk_products_stock_quantity CHECK (stock_quantity >= 0),
    CONSTRAINT chk_products_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE suppliers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(255) NOT NULL,
    phone VARCHAR(20) NULL,
    email VARCHAR(254) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    row_version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_suppliers PRIMARY KEY (id),
    CONSTRAINT uq_suppliers_code UNIQUE (code),
    CONSTRAINT chk_suppliers_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE customers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(20) NULL,
    normalized_phone VARCHAR(20) NULL,
    email VARCHAR(254) NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_customers PRIMARY KEY (id),
    CONSTRAINT uq_customers_normalized_phone UNIQUE (normalized_phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE sale_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    request_code CHAR(36) NOT NULL,
    created_by BIGINT NOT NULL,
    customer_id BIGINT NULL,
    total_amount DECIMAL(18,0) NOT NULL,
    payment_method VARCHAR(20) NOT NULL,
    sale_status VARCHAR(30) NOT NULL,
    handover_status VARCHAR(20) NOT NULL,
    change_status VARCHAR(20) NOT NULL,
    closed_at DATETIME(6) NOT NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_sale_requests PRIMARY KEY (id),
    CONSTRAINT uq_sale_requests_code UNIQUE (request_code),
    CONSTRAINT fk_sale_requests_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_sale_requests_customer FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE RESTRICT,
    CONSTRAINT chk_sale_requests_total_amount CHECK (total_amount >= 0),
    CONSTRAINT chk_sale_requests_payment_method CHECK (payment_method IN ('CASH', 'TRANSFER', 'CARD')),
    CONSTRAINT chk_sale_requests_sale_status CHECK (sale_status IN ('CHOT', 'DANG_XU_LY', 'HOAN_TAT', 'HUY', 'CHO_DOI_SOAT')),
    CONSTRAINT chk_sale_requests_handover_status CHECK (handover_status IN ('NOT_DONE', 'DONE', 'UNKNOWN')),
    CONSTRAINT chk_sale_requests_change_status CHECK (change_status IN ('NOT_DONE', 'DONE', 'UNKNOWN', 'NOT_REQUIRED')),
    INDEX idx_sale_requests_status_closed (sale_status, closed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE sale_request_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sale_request_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_code VARCHAR(50) NOT NULL,
    product_name VARCHAR(255) NOT NULL,
    unit VARCHAR(50) NOT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(18,0) NOT NULL,
    CONSTRAINT pk_sale_request_items PRIMARY KEY (id),
    CONSTRAINT uq_sale_request_items_req_product UNIQUE (sale_request_id, product_id),
    CONSTRAINT fk_sale_request_items_request FOREIGN KEY (sale_request_id) REFERENCES sale_requests (id) ON DELETE RESTRICT,
    CONSTRAINT fk_sale_request_items_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT,
    CONSTRAINT chk_sale_request_items_qty CHECK (quantity > 0),
    CONSTRAINT chk_sale_request_items_price CHECK (unit_price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE purchase_receipts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    receipt_code VARCHAR(50) NOT NULL,
    supplier_id BIGINT NOT NULL,
    created_by BIGINT NOT NULL,
    confirmed_by BIGINT NULL,
    total_amount DECIMAL(18,0) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    row_version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    confirmed_at DATETIME(6) NULL,
    CONSTRAINT pk_purchase_receipts PRIMARY KEY (id),
    CONSTRAINT uq_purchase_receipts_code UNIQUE (receipt_code),
    CONSTRAINT fk_purchase_receipts_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers (id) ON DELETE RESTRICT,
    CONSTRAINT fk_purchase_receipts_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_purchase_receipts_confirmed_by FOREIGN KEY (confirmed_by) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT chk_purchase_receipts_total_amount CHECK (total_amount >= 0),
    CONSTRAINT chk_purchase_receipts_status CHECK (status IN ('PENDING', 'CONFIRMED')),
    INDEX idx_purchase_receipts_status_created (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE purchase_receipt_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    receipt_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_code VARCHAR(50) NOT NULL,
    product_name VARCHAR(255) NOT NULL,
    unit VARCHAR(50) NOT NULL,
    quantity INT NOT NULL,
    unit_cost DECIMAL(18,0) NOT NULL,
    CONSTRAINT pk_purchase_receipt_items PRIMARY KEY (id),
    CONSTRAINT uq_purchase_receipt_items_receipt_product UNIQUE (receipt_id, product_id),
    CONSTRAINT fk_purchase_receipt_items_receipt FOREIGN KEY (receipt_id) REFERENCES purchase_receipts (id) ON DELETE RESTRICT,
    CONSTRAINT fk_purchase_receipt_items_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT,
    CONSTRAINT chk_purchase_receipt_items_qty CHECK (quantity > 0),
    CONSTRAINT chk_purchase_receipt_items_cost CHECK (unit_cost >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE operation_requests (
    id CHAR(36) NOT NULL,
    operation_type VARCHAR(50) NOT NULL,
    actor_id BIGINT NOT NULL,
    sale_request_id BIGINT NULL,
    receipt_id BIGINT NULL,
    payload_hash CHAR(64) NOT NULL,
    request_payload JSON NULL,
    status VARCHAR(30) NOT NULL,
    result_payload JSON NULL,
    error_code VARCHAR(50) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    completed_at DATETIME(6) NULL,
    CONSTRAINT pk_operation_requests PRIMARY KEY (id),
    CONSTRAINT fk_operation_requests_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_operation_requests_sale_request FOREIGN KEY (sale_request_id) REFERENCES sale_requests (id) ON DELETE RESTRICT,
    CONSTRAINT fk_operation_requests_receipt FOREIGN KEY (receipt_id) REFERENCES purchase_receipts (id) ON DELETE RESTRICT,
    CONSTRAINT chk_operation_requests_status CHECK (status IN ('PROCESSING', 'SUCCEEDED', 'FAILED_NO_COMMIT', 'UNKNOWN')),
    INDEX idx_operation_requests_type_created (operation_type, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE payment_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    sale_request_id BIGINT NOT NULL,
    operation_request_id CHAR(36) NOT NULL,
    event_type VARCHAR(20) NOT NULL,
    amount DECIMAL(18,0) NULL,
    verification_status VARCHAR(20) NOT NULL,
    external_reference VARCHAR(150) NULL,
    evidence_note VARCHAR(1000) NULL,
    recorded_by BIGINT NOT NULL,
    verified_by BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    verified_at DATETIME(6) NULL,
    CONSTRAINT pk_payment_events PRIMARY KEY (id),
    CONSTRAINT uq_payment_events_operation_request UNIQUE (operation_request_id),
    CONSTRAINT fk_payment_events_sale_request FOREIGN KEY (sale_request_id) REFERENCES sale_requests (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payment_events_operation_request FOREIGN KEY (operation_request_id) REFERENCES operation_requests (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payment_events_recorded_by FOREIGN KEY (recorded_by) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payment_events_verified_by FOREIGN KEY (verified_by) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT chk_payment_events_type CHECK (event_type IN ('RECEIVE', 'REFUND', 'CHANGE_RETURN')),
    CONSTRAINT chk_payment_events_amount CHECK (amount IS NULL OR amount >= 0),
    CONSTRAINT chk_payment_events_status CHECK (verification_status IN ('PENDING', 'CONFIRMED', 'NOT_OCCURRED', 'UNKNOWN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_code VARCHAR(50) NOT NULL,
    sale_request_id BIGINT NOT NULL,
    customer_id BIGINT NULL,
    seller_id BIGINT NOT NULL,
    total_amount DECIMAL(18,0) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_orders PRIMARY KEY (id),
    CONSTRAINT uq_orders_code UNIQUE (order_code),
    CONSTRAINT uq_orders_sale_request UNIQUE (sale_request_id),
    CONSTRAINT fk_orders_sale_request FOREIGN KEY (sale_request_id) REFERENCES sale_requests (id) ON DELETE RESTRICT,
    CONSTRAINT fk_orders_customer FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE RESTRICT,
    CONSTRAINT fk_orders_seller FOREIGN KEY (seller_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT chk_orders_total_amount CHECK (total_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE order_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_code VARCHAR(50) NOT NULL,
    product_name VARCHAR(255) NOT NULL,
    unit VARCHAR(50) NOT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(18,0) NOT NULL,
    CONSTRAINT pk_order_items PRIMARY KEY (id),
    CONSTRAINT uq_order_items_order_product UNIQUE (order_id, product_id),
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT,
    CONSTRAINT fk_order_items_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT,
    CONSTRAINT chk_order_items_qty CHECK (quantity > 0),
    CONSTRAINT chk_order_items_price CHECK (unit_price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE invoices (
    id BIGINT NOT NULL AUTO_INCREMENT,
    invoice_code VARCHAR(50) NOT NULL,
    order_id BIGINT NOT NULL,
    total_amount DECIMAL(18,0) NOT NULL,
    payment_method VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    issued_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_invoices PRIMARY KEY (id),
    CONSTRAINT uq_invoices_code UNIQUE (invoice_code),
    CONSTRAINT uq_invoices_order UNIQUE (order_id),
    CONSTRAINT fk_invoices_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT,
    CONSTRAINT chk_invoices_total_amount CHECK (total_amount >= 0),
    CONSTRAINT chk_invoices_payment_method CHECK (payment_method IN ('CASH', 'TRANSFER', 'CARD')),
    CONSTRAINT chk_invoices_status CHECK (status = 'COMPLETED'),
    INDEX idx_invoices_status_issued (status, issued_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE stock_movements (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    operation_request_id CHAR(36) NOT NULL,
    movement_type VARCHAR(20) NOT NULL,
    stock_before INT NOT NULL,
    quantity_change INT NOT NULL,
    stock_after INT NOT NULL,
    stock_version_after BIGINT NOT NULL,
    receipt_item_id BIGINT NULL,
    order_item_id BIGINT NULL,
    reason VARCHAR(500) NULL,
    performed_by BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_stock_movements PRIMARY KEY (id),
    CONSTRAINT uq_stock_movements_op_product UNIQUE (operation_request_id, product_id),
    CONSTRAINT uq_stock_movements_product_version UNIQUE (product_id, stock_version_after),
    CONSTRAINT uq_stock_movements_receipt_item UNIQUE (receipt_item_id),
    CONSTRAINT uq_stock_movements_order_item UNIQUE (order_item_id),
    CONSTRAINT fk_stock_movements_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_movements_operation FOREIGN KEY (operation_request_id) REFERENCES operation_requests (id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_movements_receipt_item FOREIGN KEY (receipt_item_id) REFERENCES purchase_receipt_items (id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_movements_order_item FOREIGN KEY (order_item_id) REFERENCES order_items (id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_movements_performed_by FOREIGN KEY (performed_by) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT chk_stock_movements_type CHECK (movement_type IN ('IMPORT', 'EXPORT', 'SALE', 'ADJUSTMENT')),
    CONSTRAINT chk_stock_movements_stock_before CHECK (stock_before >= 0),
    CONSTRAINT chk_stock_movements_qty_change CHECK (quantity_change <> 0),
    CONSTRAINT chk_stock_movements_stock_after CHECK (stock_after >= 0 AND stock_after = stock_before + quantity_change),
    INDEX idx_stock_movements_product_created (product_id, created_at),
    INDEX idx_stock_movements_type_created (movement_type, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE audit_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    operation_request_id CHAR(36) NOT NULL,
    actor_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    entity_type VARCHAR(50) NOT NULL,
    entity_id VARCHAR(64) NULL,
    result VARCHAR(30) NOT NULL,
    details JSON NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_audit_logs PRIMARY KEY (id),
    CONSTRAINT fk_audit_logs_operation FOREIGN KEY (operation_request_id) REFERENCES operation_requests (id) ON DELETE RESTRICT,
    CONSTRAINT fk_audit_logs_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE RESTRICT,
    INDEX idx_audit_logs_entity (entity_type, entity_id),
    INDEX idx_audit_logs_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
