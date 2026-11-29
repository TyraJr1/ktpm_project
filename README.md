# KTPM Project — Hệ thống quản lý bán hàng cửa hàng văn phòng phẩm

Hệ thống được xây dựng theo kiến trúc **Multi-Tier + MVC** (`Frontend Vite JS → Spring MVC REST Controller → Service → Repository → MySQL InnoDB`), bám sát đặc tả Chương I–III trong tài liệu `report_KTPM_chương_1-2-3_ck (t).docx`.

## Kiến trúc dữ liệu & Bảo mật chính

- **17 bảng dữ liệu, 31 khóa ngoại đơn (`ON DELETE RESTRICT`)**: quản lý đồng bộ từ xác thực phiên (`users`, `user_sessions`), danh mục/sản phẩm/NCC/khách hàng, bán hàng 4 bước & đối soát (`sale_requests`, `sale_request_items`, `payment_events`, `orders`, `order_items`, `invoices`), nhập/xuất/kiểm kê kho (`purchase_receipts`, `purchase_receipt_items`, `stock_movements`), đến chống ghi nhận trùng và truy vết (`operation_requests`, `audit_logs`).
- **3 vai trò (`MANAGER`, `SALES`, `WAREHOUSE`)**: JWT kết hợp kiểm tra phiên DB `user_sessions` và `auth_version` trên mọi request; tự động thu hồi phiên khi đăng xuất, khóa tài khoản, đổi quyền, đổi mật khẩu hoặc đặt lại mật khẩu tạm; bắt buộc đổi mật khẩu tạm ở lần đăng nhập đầu (`must_change_password`).
- **Giao dịch đồng thời**: khóa bi quan `SELECT ... FOR UPDATE`, chống ghi đè bằng `row_version`, chống lỗi ABA kiểm kê bằng `stock_version`, kiểm soát idempotency bằng `X-Operation-Request-Id` / `operation_requests`.

## Tài khoản demo (Flyway `V5__seed_ck_demo_data.sql`)

Mật khẩu mặc định phát triển cho cả 3 tài khoản: `Demo@123`
- `admin01` (`MANAGER` — Quản lý)
- `sales01` (`SALES` — Nhân viên bán hàng)
- `warehouse01` (`WAREHOUSE` — Nhân viên kho)

## Chạy nhanh trong môi trường phát triển

1. Tạo database rỗng MySQL/MariaDB:
   ```sql
   CREATE DATABASE IF NOT EXISTS ktpm_sales_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```
   *(Backend tự chạy Flyway `V1`–`V5` khi khởi động; không chạy `database/schema.sql` trước Flyway trên cùng DB).*
2. Chạy kiểm thử và khởi động Backend (`http://localhost:8080`):
   ```bash
   cd backend
   mvn test
   mvn spring-boot:run
   ```
3. Cài đặt và chạy Frontend (`http://localhost:5173`):
   ```bash
   cd frontend
   npm ci
   npm run dev
   ```
   Build production: `npm run build`.
