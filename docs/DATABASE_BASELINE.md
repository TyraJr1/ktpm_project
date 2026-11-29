# Database Baseline (17 Bảng, 31 Khóa Ngoại Đơn)

## Thông số chuẩn theo Chương III Mục III (`Bảng 3.52`–`Bảng 3.68`)

- **Nguồn đặc tả**: `report_KTPM_chương_1-2-3_ck (t).docx` (Mục III: Thiết kế cơ sở dữ liệu).
- **Hệ quản trị**: MySQL 8.4 LTS / MariaDB tương thích `CHECK`, engine `InnoDB`, charset `utf8mb4_unicode_ci`.
- **Tổng số bảng nghiệp vụ**: **17 bảng**.
- **Tổng số khóa ngoại đơn**: **31 khóa ngoại** (toàn bộ dùng `ON DELETE RESTRICT` để bảo toàn chứng từ và lịch sử).
- **Quy ước kiểu dữ liệu**:
  - Định danh số: `BIGINT AUTO_INCREMENT` (15 bảng); định danh UUID: `CHAR(36)` (`user_sessions.id`, `operation_requests.id`, `sale_requests.request_code`).
  - Tiền VNĐ nguyên: `DECIMAL(18,0)`.
  - Múi giờ lưu trữ: `DATETIME(6)` chuẩn UTC; lọc/hiển thị theo giờ Việt Nam (`Asia/Ho_Chi_Minh`, UTC+7).
  - Băm SHA-256: `CHAR(64)`; chi tiết có cấu trúc: `JSON`.

## Danh sách 17 bảng

1. `users` — Tài khoản nội bộ (`role` ∈ `MANAGER|SALES|WAREHOUSE`, `must_change_password`, `auth_version`, `row_version`) — 0 FK.
2. `user_sessions` — Phiên đăng nhập (`id CHAR(36)`, `expires_at`, `revoked_at`) — 1 FK (`user_id → users.id`).
3. `categories` — Danh mục sản phẩm (`name` duy nhất, `status`, `row_version`) — 0 FK.
4. `products` — Sản phẩm (`category_id`, `code`, `unit`, `sale_price DECIMAL(18,0)`, `stock_quantity INT >= 0`, `stock_version`, `row_version`, `image_path`) — 1 FK.
5. `suppliers` — Nhà cung cấp (`code`, `name`, `status`, `row_version`) — 0 FK.
6. `customers` — Khách hàng (`full_name`, `phone`, `normalized_phone UNIQUE NULLABLE`, `row_version`) — 0 FK.
7. `sale_requests` — Yêu cầu bán hàng đã chốt (`request_code CHAR(36) UNIQUE`, `sale_status`, `handover_status`, `change_status`) — 2 FKs (`created_by`, `customer_id`).
8. `sale_request_items` — Dòng hàng chốt (`UNIQUE(sale_request_id, product_id)`, snapshot `product_code`, `product_name`, `unit`, `unit_price`) — 2 FKs.
9. `payment_events` — Sự kiện thu/hoàn/tiền thừa (`operation_request_id UNIQUE`, `event_type`, `verification_status`) — 4 FKs (`sale_request_id`, `operation_request_id`, `recorded_by`, `verified_by`).
10. `orders` — Đơn hàng hoàn tất (`order_code UNIQUE`, `sale_request_id UNIQUE`) — 3 FKs (`sale_request_id`, `customer_id`, `seller_id`).
11. `order_items` — Chi tiết đơn hàng hoàn tất (`UNIQUE(order_id, product_id)`, snapshot giá lịch sử) — 2 FKs.
12. `invoices` — Hóa đơn hoàn tất (`invoice_code UNIQUE`, `order_id UNIQUE`, `status = 'COMPLETED'`) — 1 FK.
13. `purchase_receipts` — Phiếu nhập hàng (`PENDING` | `CONFIRMED`, `confirmed_by`, `confirmed_at`, `row_version`) — 3 FKs (`supplier_id`, `created_by`, `confirmed_by`).
14. `purchase_receipt_items` — Chi tiết phiếu nhập (`UNIQUE(receipt_id, product_id)`) — 2 FKs.
15. `stock_movements` — Lịch sử biến động kho chỉ đọc (`IMPORT|EXPORT|SALE|ADJUSTMENT`, `stock_before`, `quantity_change`, `stock_after`, `stock_version_after`, `UNIQUE(operation_request_id, product_id)`, `UNIQUE(product_id, stock_version_after)`) — 5 FKs (`product_id`, `operation_request_id`, `receipt_item_id`, `order_item_id`, `performed_by`).
16. `operation_requests` — Kiểm soát idempotency (`id CHAR(36)`, `payload_hash CHAR(64)`, `request_payload JSON`, `status`, `result_payload JSON`) — 3 FKs (`actor_id`, `sale_request_id`, `receipt_id`).
17. `audit_logs` — Nhật ký truy vết hành động & kết quả (không chứa bí mật) — 2 FKs (`operation_request_id`, `actor_id`).

Tổng cộng: $0+1+0+1+0+0+2+2+4+3+2+1+3+2+5+3+2 = 31$ khóa ngoại đơn.

## Flyway Migrations

- `V1__baseline_schema.sql`, `V2__seed_demo_users.sql`, `V3__add_product_image_url.sql`: giữ nguyên lịch sử cho database đã chạy từ trước.
- `V4__align_schema_to_ck_spec.sql`: nâng cấp toàn bộ lược đồ từ 11 bảng sang 17 bảng / 31 khóa ngoại, ánh xạ role `ADMIN → MANAGER`, `SALES_STAFF → SALES`, `WAREHOUSE_STAFF → WAREHOUSE`, chuyển `DECIMAL(18,0)` và `DATETIME(6)`.
- `V5__seed_ck_demo_data.sql`: đảm bảo 3 tài khoản demo (`admin01`, `sales01`, `warehouse01`, mật khẩu `Demo@123`), danh mục/sản phẩm/nhà cung cấp mẫu và nhập tồn đầu kỳ thông qua phiếu nhập `PNK-SEED-001` kèm `stock_movements`.
