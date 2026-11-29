# TASK-013 — Thiết kế lại giao diện Nhân viên bán hàng gọn gàng theo bố cục tham chiếu

## Mục tiêu

Nâng cấp toàn bộ giao diện module Nhân viên bán hàng (Sales Shell, Tổng quan, Bán hàng tại quầy POS, Tra cứu hóa đơn, Đối soát giao dịch, Khách hàng) sang bố cục gọn, rõ ràng, hiện đại với hệ màu navy và xanh dương đậm theo các màn hình tham chiếu; giữ nguyên toàn bộ API, route, business rule, validation, idempotency, authorization, backend và database.

## Requirement

- Yêu cầu người dùng: sửa lại giao diện nhân viên bán hàng cho gọn gàng và gần với bố cục tham chiếu (POS 2 cột kèm thanh tiến trình 4 bước, Tra cứu và chi tiết hóa đơn 2 cột master-detail, sidebar navy gọn).
- Không thay đổi nghiệp vụ, không thêm chức năng ngoài phạm vi hiện có và không dùng dữ liệu giả.
- Không ảnh hưởng giao diện Admin, Kho, Đăng nhập hoặc Đổi mật khẩu.

## Business Rule

- Giữ nguyên toàn bộ business rule của quy trình bán hàng 4 bước (`UC-BH01`..`UC-BH03`), xử lý `PRICE_CHANGED`, `operationRequestId`, thanh toán `CASH`/`TRANSFER`/`CARD`, đối soát, hoàn tiền, hủy yêu cầu, bàn giao hàng / trả tiền thừa và tra cứu hóa đơn / khách hàng.
- Toàn bộ danh sách, bộ lọc và chi tiết tiếp tục gọi API thật từ backend.

## Use Case

- Giữ nguyên các route `/sales/dashboard`, `/sales/orders`, `/sales/order-history`, `/sales/reconciliation`, `/sales/customers` và `/change-password`.

## Phạm vi ảnh hưởng

- `SalesShell` (sidebar navy gọn, topbar trắng gọn).
- Các trang của role `SALES`:
  - `SaleDashboardPage.js`
  - `SaleOrderPage.js`
  - `OrderHistoryPage.js`
  - `SalesReconciliationPage.js`
  - `CustomerPage.js`
- CSS và UI helper riêng cho Sales (`sales.css` scope dưới `.sales-layout`, `salesUi.js`).

## File thay đổi

- `frontend/src/styles/sales.css` (tạo mới, scope hoàn toàn dưới `.sales-layout`).
- `frontend/src/utils/salesUi.js` (tạo mới: SVG icon helper và phân trang đánh số kèm chọn số dòng/trang).
- `frontend/src/main.js` (import `./styles/sales.css`).
- `frontend/src/components/SalesShell.js` (cập nhật shell riêng `.sales-layout`).
- `frontend/src/pages/SaleOrderPage.js` (cập nhật bố cục POS 4 bước + 2 cột gọn).
- `frontend/src/pages/OrderHistoryPage.js` (cập nhật bố cục Tra cứu & chi tiết hóa đơn 2 cột master-detail).
- `frontend/src/pages/SaleDashboardPage.js` (cập nhật tổng quan bán hàng gọn).
- `frontend/src/pages/SalesReconciliationPage.js` (cập nhật đối soát 2 cột master-detail).
- `frontend/src/pages/CustomerPage.js` (cập nhật quản lý khách hàng + lịch sử mua 2 cột master-detail).

## Entity

`NONE`

## DTO

`NONE`

## Service

`NONE`

## Repository

`NONE`

## Database impact

`NONE`

## API impact

`NONE`

## UI impact

- Sidebar navy gọn (`236px`), menu có icon rõ ràng, mục đang chọn màu xanh dương nổi bật, minh họa văn phòng phẩm tinh tế ở chân sidebar và nút đăng xuất giữ nguyên cơ chế xử lý phiên.
- Topbar trắng gọn (`60px`), hiển thị tiêu đề trang bên trái, nút hành động nhanh + thông tin nhân viên + nút đăng xuất bên phải.
- Màn hình **Bán hàng tại quầy (POS)**: thanh tiến trình 4 bước ngang phía trên, bảng sản phẩm bên trái (tìm kiếm, lọc danh mục, nút `+ Thêm` gọn, phân trang đánh số), khối **Thông tin giao dịch** bên phải (trạng thái, radio `Khách mua lẻ` / `Chọn khách hàng`, thêm nhanh khách hàng, bảng giỏ hàng có stepper `− / +`, tổng tiền nổi bật, chọn phương thức thanh toán, nút `Xóa giỏ hàng` & `Chốt yêu cầu bán hàng`). Các bước 2–4 giữ đầy đủ luồng xác minh thanh toán, lập hóa đơn và bàn giao.
- Màn hình **Tra cứu và chi tiết hóa đơn**: cột trái gồm khối *Điều kiện tra cứu* (mã hóa đơn, mã đơn hàng, khách hàng, phương thức thanh toán, khoảng thời gian) và *Danh sách hóa đơn (hoàn tất)* với dòng đang chọn được tô sáng; cột phải hiển thị *Chi tiết hóa đơn*, danh sách sản phẩm theo giá lịch sử và tổng tiền.
- Màn hình **Tổng quan**, **Đối soát giao dịch**, **Khách hàng** đồng bộ cùng hệ card, bảng gọn và phân trang đánh số.

## Test

- `npm --prefix ktpm_project/frontend run build`
- `git -C ktpm_project diff --check`

## Regression Test

- Giữ nguyên ID/event của `#header-logout`, `#sidebar-logout`, `#sidebar-menu-toggle`, `a[data-link]`.
- Giữ nguyên tương thích của `ChangePasswordPage.js` khi gọi `renderSalesShell(root, auth, html, { active: 'Đổi mật khẩu', eyebrow: 'Tài Khoản Cá Nhân' })`.
- Không chỉnh sửa `ShellBase.js`, `AppShell.js`, `WarehouseShell.js`, `main.css`, backend hoặc database.

## Những phần không được sửa

- Backend Java/Spring Boot, MySQL schema/seed/migration, API contract, Admin pages, Warehouse pages, Login page, `ShellBase.js`.

## Rủi ro

- Màn hình nhỏ / mobile: đã bổ sung breakpoint `1180px`, `960px`, `640px` để thu gọn sidebar và xếp chồng các lưới 2 cột thành 1 cột.
- Chưa chạy kiểm thử tương tác trực tiếp với backend/MySQL thật trong phiên làm việc này vì máy chủ backend/MySQL không chạy sẵn.

## Kết quả

`PARTIAL — FRONTEND SALES UI REDESIGNED AND BUILD VERIFIED`

- `npm --prefix ktpm_project/frontend run build`: PASS (Vite v7.3.7, 34 modules transformed, `dist/index.html`, `dist/assets/index-DAqo57ao.css`, `dist/assets/index-CFQiK4iy.js`).
- `git -C ktpm_project diff --check`: PASS (không có lỗi khoảng trắng/xung đột).
- Chưa kiểm thử end-to-end với backend/MySQL đang chạy trong phiên này.
