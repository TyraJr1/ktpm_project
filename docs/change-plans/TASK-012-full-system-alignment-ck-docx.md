# TASK-012: Full-System Alignment to `report_KTPM_chương_1-2-3_ck (t).docx`

## Mục tiêu
Đồng bộ toàn bộ hệ thống (`database`, `Flyway`, `backend`, `frontend`, `tests`, `docs`) bám sát đặc tả chính thức trong Chương I–III của tài liệu `report_KTPM_chương_1-2-3_ck (t).docx` (bản cập nhật siết chặt cơ chế bảo mật tại Chương I):
- 3 vai trò tĩnh: `MANAGER` (Quản lý), `SALES` (Nhân viên bán hàng), `WAREHOUSE` (Nhân viên kho).
- Kiến trúc Multi-Tier + MVC: `Frontend → REST Controller → Service → Repository → MySQL`.
- Lược đồ dữ liệu 17 bảng, 31 khóa ngoại đơn (`users`, `user_sessions`, `categories`, `products`, `suppliers`, `customers`, `sale_requests`, `sale_request_items`, `payment_events`, `orders`, `order_items`, `invoices`, `purchase_receipts`, `purchase_receipt_items`, `stock_movements`, `operation_requests`, `audit_logs`).
- Đầy đủ 48 Use Case thực thi (`UC-DC01..07`, `UC-QL01.01..07`, `UC-QL02.01..05`, `UC-QL03.01..04`, `UC-QL04.01..04`, `UC-QL05.01..02`, `UC-QL06`, `UC-BH01.01..04`, `UC-BH02.01..04`, `UC-BH03`, `UC-KHO01`, `UC-KHO02.01..03`, `UC-KHO03..07`).
- Kiểm soát phiên (`user_sessions`, `auth_version`, `must_change_password`), chống ghi nhận trùng và đối soát (`operation_requests`, `audit_logs`), khóa bi quan (`SELECT ... FOR UPDATE`), kiểm kê theo `stock_version`, và múi giờ `Asia/Ho_Chi_Minh`.

## Requirement
- Chương I (mục 3, II.9, II.10) & Chương II Mục VIII (Bảng 2.1, 2.3, 2.5) & Mục IX (Bảng 2.7, 2.8) của `report_KTPM_chương_1-2-3_ck (t).docx`.
- Quy tắc `Q1–Q5`, `QL_QĐ01..10`, `BH_QĐ01..05`, `KHO_QĐ01..05`, các biểu mẫu `DC_BM01..02`, `QL_BM01..08`, `BH_BM01..06`, `KHO_BM01..06`.

## Business Rule
- Xác thực & thu hồi phiên: `auth_version`, `user_sessions.revoked_at`, `must_change_password` bắt buộc đổi trước khi truy cập nghiệp vụ.
- Tài khoản: không tự khóa/xóa/hạ quyền, không làm mất `MANAGER` đang hoạt động cuối cùng, mật khẩu tạm ngẫu nhiên >= 8 ký tự (chữ hoa, chữ thường, số, không khoảng trắng), xóa có điều kiện.
- Danh mục/Sản phẩm/Nhà cung cấp: `row_version` chống ghi đè, không chỉnh sửa trực tiếp tồn kho từ quản lý sản phẩm, `unit` khóa khi đã có giao dịch, ảnh chỉ JPG/PNG/WEBP <= 5MB, xóa có điều kiện.
- Bán hàng 4 bước: `Lập giỏ → Chốt yêu cầu (sale_requests CHOT) → Xác minh thanh toán (payment_events) → Xác nhận bán (orders, order_items, invoices, stock_movements, products FOR UPDATE)` + đối soát `UC-BH03`.
- Kho: phiếu nhập `PENDING` trước khi `CONFIRMED`, cho phép sửa dòng khi `PENDING` (cùng sản phẩm + cùng giá cộng dồn, khác giá tách phiếu), xuất kho (`EXPORT`), kiểm kê theo `stock_version` (`ADJUSTMENT`, chênh lệch 0 không ghi biến động), xác minh yêu cầu kho `UC-KHO07`.
- Báo cáo: tính theo giờ Việt Nam, chỉ hóa đơn `COMPLETED`, đếm cả hóa đơn 0 đồng, top sản phẩm theo số lượng giảm dần + mã tăng dần, tồn kho theo 3 mức không chồng lấn (`0`, `1–10`, `> 10`).

## Use Case
- `UC-DC01` .. `UC-DC07`
- `UC-QL01.01` .. `UC-QL01.07`, `UC-QL02.01` .. `UC-QL02.05`, `UC-QL03.01` .. `UC-QL03.04`, `UC-QL04.01` .. `UC-QL04.04`, `UC-QL05.01` .. `UC-QL05.02`, `UC-QL06`
- `UC-BH01.01` .. `UC-BH01.04`, `UC-BH02.01` .. `UC-BH02.04`, `UC-BH03`
- `UC-KHO01`, `UC-KHO02.01` .. `UC-KHO02.03`, `UC-KHO03` .. `UC-KHO07`

## Phạm vi ảnh hưởng
- Database migrations & baseline scripts (`V4`, `V5`, `schema.sql`, `seed.sql`, `application.yml`).
- Toàn bộ tầng Entity, Repository, Service, Controller, DTO, Security, Exception của Backend.
- Toàn bộ Auth store, Route guard, API client, Shells, Pages, Styles của Frontend.
- Bộ Unit/Integration Tests và tài liệu đối chiếu (`REPORT_BASELINE.md`, `DATABASE_BASELINE.md`, `TRACEABILITY_MATRIX.md`, `README.md`).

## File thay đổi
- `backend/src/main/resources/db/migration/V4__align_schema_to_ck_spec.sql`, `V5__seed_ck_demo_data.sql`
- `database/schema.sql`, `database/seed.sql`
- `backend/src/main/resources/application.yml`
- `backend/src/main/java/com/ktpm/salesmanagement/**`
- `frontend/src/**`
- `backend/src/test/java/com/ktpm/salesmanagement/**`
- `docs/REPORT_BASELINE.md`, `docs/DATABASE_BASELINE.md`, `docs/TRACEABILITY_MATRIX.md`, `README.md`, `database/README.md`

## Entity / DTO / Service / Repository
- 17 Entity khớp chính xác Bảng 3.52–3.68.
- 17 Repository với các truy vấn PESSIMISTIC_WRITE (`FOR UPDATE`) và phân trang mặc định 20 bản ghi.
- Service tập trung quy tắc nghiệp vụ, transaction InnoDB, `OperationRequestService`, `AuditLogService`, `VietnamTime`, `StockAlertLevel`, `ValidationRules`.
- Controller tách rõ theo 4 nhóm: `Auth`, `Admin` (`MANAGER`), `Sales` (`SALES`), `Warehouse` (`WAREHOUSE`).

## Database impact
- Không xóa `V1`, `V2`, `V3`. Thêm `V4__align_schema_to_ck_spec.sql` chuyển đổi 11 bảng cũ sang 17 bảng, 31 khóa ngoại đơn (`ON DELETE RESTRICT`), kiểu `DECIMAL(18,0)`, `DATETIME(6)`, `CHAR(36)`, `CHAR(64)`, `JSON`, và thêm `V5__seed_ck_demo_data.sql`.

## API impact
- Role chuẩn hóa: `MANAGER`, `SALES`, `WAREHOUSE`.
- Bổ sung `/api/auth/change-password`, `/api/auth/me`, `/api/admin/dashboard`, các endpoint khóa/đổi quyền/đặt lại mật khẩu/xóa có điều kiện, POS 4 bước + đối soát (`/api/sales/sale-requests/**`), kiểm kê theo checkpoint & xác minh yêu cầu kho (`/api/warehouse/products/{id}/checkpoint`, `/api/warehouse/adjustments/check`, `/api/warehouse/movements`, `/api/warehouse/operations/**`).

## UI impact
- Cập nhật login + màn hình đổi mật khẩu bắt buộc (`DC_BM02`) và tự nguyện.
- Cập nhật giao diện Quản lý (`QL_BM01..08`), Nhân viên bán hàng (`BH_BM01..06` + POS 4 bước + Đối soát), Nhân viên kho (`KHO_BM01..06` + Kiểm kê & Xác minh yêu cầu).

## Test & Regression Test
- Cập nhật và chạy đầy đủ JUnit tests (`EntityMappingTests`, `JwtServiceTest`, `AuthenticationSecurityIntegrationTest`, tất cả Service unit tests), `mvn test-compile`, `npm run build`, và kiểm thử tích hợp trên MariaDB thực tế.

## Những phần không được sửa
- Không xóa migration `V1`, `V2`, `V3`.
- Không tự thêm các tính năng ngoài phạm vi (thanh toán trực tuyến, giao hàng, hóa đơn điện tử thuế, VAT/chiết khấu/công nợ, trả hàng/hủy hóa đơn, xuất Excel/PDF, đa chi nhánh, cổng khách hàng).

## Rủi ro
- Khác biệt cú pháp giữa MySQL 8.4 và MariaDB 13 khi Hibernate `ddl-auto: validate` kiểm tra `JSON`, `CHAR(36)`, `CHAR(64)`, `DECIMAL(18,0)`, `DATETIME(6)`. Cần kiểm chứng trực tiếp trên MariaDB thực tế.

## Kết quả
- `VERIFIED` — Đã hoàn tất đồng bộ toàn hệ thống theo Chương I–III của `report_KTPM_chương_1-2-3_ck (t).docx` với các kết quả kiểm chứng thực tế:
  1. **Database & Migrations (MariaDB 13.1.2)**:
     - Import trực tiếp `database/schema.sql` + `database/seed.sql` vào `ktpm_sales_db`: **17 bảng**, **31 khóa ngoại (`FOREIGN KEY`)**, 0 lỗi SQL; nạp đủ dữ liệu demo ban đầu (3 tài khoản `admin01`/`sales01`/`warehouse01`, 2 danh mục, 1 nhà cung cấp, 1 sản phẩm).
     - Khởi chạy Spring Boot với `SPRING_FLYWAY_ENABLED=true` và `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`: áp dụng thành công **5 migration (`V1..V5`)**, Hibernate xác thực toàn bộ 17 entity/bảng và 31 FK không lỗi (`ktpm_flyway_test`). Lưu ý môi trường test cục bộ dùng MariaDB 13.1 + `mysql-connector-j:9.7.0` cần cấu hình dialect/metadata (`MariaDBDialect`, `hibernate.temp.use_jdbc_metadata_defaults=false`) do bảng `INFORMATION_SCHEMA.KEYWORDS` của MariaDB khác cột `RESERVED` của MySQL 8+.
  2. **Backend JUnit Tests (`mvn -f ktpm_project/backend/pom.xml test -o -Daether.syncContext.named.factory=noop`)**:
     - Sau lần chỉnh sửa cuối (`application.yml` với `TRANSACTION_READ_COMMITTED`, `GlobalExceptionHandler` bắt `SnapshotIsolationException`/`LockAcquisitionException` -> `409 LOCK_CONTENTION` và log 500 chi tiết, bỏ `JOIN FETCH i.product` khỏi `SaleRequestItemRepository` và `PurchaseReceiptItemRepository` để tránh L1 cache đọc cũ trước `SELECT ... FOR UPDATE`):
     - **53 tests ran, 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`)**.
  3. **Kiểm thử tích hợp & tranh chấp trực tiếp (`http://127.0.0.1:18080`)**:
     - Đăng nhập 3 vai trò `MANAGER`/`SALES`/`WAREHOUSE`, chặn chéo vai trò HTTP 403, thu hồi phiên tức thì sau logout / đổi mật khẩu / reset mật khẩu / đổi vai trò / khóa tài khoản (`401`), cưỡng bức `mustChangePassword` (`403 PASSWORD_CHANGE_REQUIRED`), khóa lạc quan `rowVersion` (`409 ROW_VERSION_MISMATCH`), và bảo vệ tài khoản Quản lý cuối cùng.
     - Tranh chấp `NH-03` (2 luồng xác nhận đồng thời phiếu nhập hàng -> tồn kho tăng đúng 1 lần thành `5`, giữ nguyên `salePrice`, không phát sinh HTTP 500), `BH-01` & `BH-03` (2 luồng xác nhận bán đồng thời vượt tồn -> 1 luồng `200`, 1 luồng `409 INSUFFICIENT_STOCK` chuyển `CHO_DOI_SOAT`, lặp lại `operationRequestId` trả về cùng `orderId`), `BH-08` (hóa đơn 0đ được ghi nhận và tính vào `invoiceCount` báo cáo), `KK-03` (`409 STOCK_CHECKPOINT_CHANGED` khi `expectedStockVersion` cũ) & `KK-02` (khớp tồn không tạo `stock_movements` dư), cùng 3 API báo cáo quản lý (`summary`, `top-products`, `inventory`).
     - Log máy chủ Spring Boot trong lần chạy E2E đạt 0 dòng `ERROR` và 0 cảnh báo `DataIntegrityViolationException`.
  4. **Frontend Build (`npm --prefix ktpm_project/frontend run build`)**:
     - Vite v7.3.7 đóng gói thành công **32 modules** (`dist/index.html`, `dist/assets/*.css`, `dist/assets/*.js`), exit code `0`.
  5. **Dọn dẹp**:
     - Đã tắt toàn bộ tiến trình `mariadbd` và `Spring Boot` tạm thời và xóa `/tmp/mariadb_verify`.
