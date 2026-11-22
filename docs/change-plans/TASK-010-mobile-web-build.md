# TASK-010 — Build bản Web cho Mobile (mở trực tiếp qua 1 đường link)

## Mục tiêu

Cấu hình và build bản web (`frontend/dist`) kèm reverse proxy `/api`, hỗ trợ mở trực tiếp trên điện thoại chỉ bằng 1 đường link (qua mạng LAN Wi-Fi hoặc Public Tunnel 4G/5G), đồng thời tối ưu hiển thị responsive cho màn hình di động.

## Requirement

- Yêu cầu người dùng: code để build bản web sao cho điện thoại chỉ cần bấm vào link là vào được web.
- Tuân thủ kiến trúc và nguồn đặc tả trong `AGENTS.md`; không thêm hoặc thay đổi nghiệp vụ, database hay API contract.

## Business Rule

Không thay đổi.

## Use Case

Người dùng trên điện thoại (Android/iOS) bấm vào đường link web (LAN hoặc Public URL) để truy cập giao diện đăng nhập và các phân hệ Admin, Bán hàng, Kho hàng mà không bị chặn bởi `127.0.0.1`, lỗi gọi `localhost:8080` trên điện thoại hay lỗi CORS.

## Phạm vi ảnh hưởng

- Cấu hình Vite dev/preview server và API base URL ở frontend.
- Cấu hình CORS origin pattern ở backend.
- CSS responsive cho các lưới inline trên màn hình nhỏ và metadata Mobile Web / PWA.
- Script hỗ trợ build và tạo link/mã QR cho điện thoại.

## File thay đổi

- `frontend/vite.config.js`
- `frontend/package.json`
- `frontend/src/api/client.js`
- `frontend/index.html`
- `frontend/public/manifest.webmanifest`
- `frontend/src/styles/main.css`
- `frontend/src/components/AppShell.js`
- `frontend/src/components/SalesShell.js`
- `frontend/src/components/WarehouseShell.js`
- `frontend/src/pages/SaleOrderPage.js`
- `frontend/src/pages/WarehouseReceiptPage.js`
- `backend/src/main/java/com/ktpm/salesmanagement/security/SecurityConfig.java`
- `backend/src/main/resources/application.yml`
- `scripts/run-mobile-web.sh`
- `scripts/run-mobile-web.ps1`
- `README.md`
- `docs/change-plans/TASK-010-mobile-web-build.md`

## Entity

Không thay đổi.

## DTO

Không thay đổi.

## Service

Không thay đổi.

## Repository

Không thay đổi.

## Database impact

Không thay đổi schema hoặc migration.

## API impact

Không thay đổi endpoint, request/response hoặc phân quyền. Bổ sung proxy `/api` trên Vite (`server` & `preview`) trỏ về backend `http://127.0.0.1:8080` để điện thoại chỉ cần truy cập 1 cổng/link duy nhất.

## UI impact

- Giao diện mobile (`<= 900px`, `<= 640px`) tự động xếp chồng cho màn hình POS (`SaleOrderPage`), khung chọn hàng nhập kho (`WarehouseReceiptPage`) và các bộ lọc nhiều cột (`.data-filter`).
- Trên màn hình điện thoại (`<= 640px`), thanh điều hướng của cả 3 phân hệ (`AppShell`, `SalesShell`, `WarehouseShell`) thu gọn thành menu đóng/mở với nút bấm đặt ở góc trên cùng bên phải, cùng hàng với logo và tên cửa hàng.
- Trên màn hình điện thoại (`<= 640px`), ẩn cụm avatar và nút đăng xuất (`.topbar__user`) ở góc trên bên phải của `.topbar`, giữ nút Đăng xuất (`#sidebar-logout`) bên trong menu Danh mục.
- Thêm Web App Manifest để hỗ trợ mở toàn màn hình khi ghim ra màn hình chính điện thoại.

## Test

- Build frontend (`npm run build`).
- Chạy unit/integration test backend (`mvn test`).
- Kiểm tra truy cập HTTP tới bản build (`vite preview`) và định tuyến `/api`.

## Regression Test

- Chạy toàn bộ test suite của backend (`mvn test`).
- Đảm bảo logic gọi API trên máy tính (`localhost`) và trên điện thoại (LAN IP / tunnel) đều hoạt động.

## Những phần không được sửa

Báo cáo Word, Entity/DTO/Controller/Service/Repository, database schema, migration, business rule, role và API contract.

## Rủi ro

- Điện thoại và máy tính khác mạng Wi-Fi khi dùng link LAN: giải quyết bằng tùy chọn `--public` tạo link HTTPS công khai.
- Tường lửa máy chủ chặn cổng `4173` hoặc `5173` khi truy cập qua LAN.

## Kết quả

PARTIAL — đã build thành công bản web cho mobile và kiểm chứng qua test/build; kết nối MySQL runtime phụ thuộc môi trường máy chạy.
