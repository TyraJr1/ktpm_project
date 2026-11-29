# MySQL Database Baseline (17 Bảng, 31 Khóa Ngoại)

## Nền tảng

- DBMS: MySQL 8.4 LTS (hoặc MariaDB hỗ trợ `CHECK`, `JSON`, `DATETIME(6)`).
- Database name: `ktpm_sales_db`.
- Logical schema: **17 bảng, 31 khóa ngoại đơn (`ON DELETE RESTRICT`)** khớp `docs/DATABASE_BASELINE.md` và `Bảng 3.52`–`3.68` của `report_KTPM_chương_1-2-3_ck (t).docx`.
- Character set: `utf8mb4`, Storage engine: `InnoDB`.

## Cách khởi tạo trên database mới

1. Tạo database rỗng `ktpm_sales_db`.
2. **Cách khuyến nghị (khi chạy ứng dụng)**: Khởi động Spring Boot Backend, Flyway sẽ tự động chạy lần lượt `V1` → `V5` để tạo và nâng cấp lên 17 bảng kèm dữ liệu mẫu.
3. **Cách thủ công bằng SQL thuần (chỉ dùng kiểm thử độc lập trên DB rỗng khác, không chạy đè lên DB dùng Flyway)**:
   Chạy `database/schema.sql` rồi chạy `database/seed.sql`.

## Danh sách 17 bảng

`users`, `user_sessions`, `categories`, `products`, `suppliers`, `customers`, `sale_requests`, `sale_request_items`, `payment_events`, `orders`, `order_items`, `invoices`, `purchase_receipts`, `purchase_receipt_items`, `stock_movements`, `operation_requests`, `audit_logs`.
