# TASK-011: Product Image Upload & Display Across All Pages

## Mục tiêu
- Thêm chức năng tải lên (upload) hình ảnh sản phẩm từ bộ nhớ máy tính trên trang Quản lý sản phẩm của Admin (khi thêm mới hoặc chỉnh sửa sản phẩm).
- Lưu đường dẫn hình ảnh vào cơ sở dữ liệu và cập nhật tất cả các trang có hiển thị sản phẩm (Admin, Bán hàng POS, Kho) để hiển thị hình ảnh sản phẩm đồng bộ.

## Phạm vi ảnh hưởng
- **Database**: Thêm cột `image_url VARCHAR(500) NULL` vào bảng `products` qua migration Flyway `V3__add_product_image_url.sql` và đồng bộ `database/schema.sql`.
- **Entity**: `Product` (thêm field `imageUrl`).
- **DTO**:
  - Request: `ProductRequest` (thêm `imageUrl`).
  - Response: `ImageUploadResponse` (mới), `ProductResponse`, `InventoryItemResponse`, `TopProductResponse`, `InvoiceLineResponse`, `PurchaseReceiptLineResponse`, `StockTransactionResponse`.
- **Repository**: `TopSellingProductView`, `OrderDetailRepository`.
- **Service**: `ProductImageStorageService`, `ProductImageStorageServiceImpl` (mới), cập nhật mapping trong `AdminCatalogServiceImpl`, `AdminReportServiceImpl`, `SalesOrderServiceImpl`, `SalesCustomerServiceImpl`, `InvoiceQueryServiceImpl`, `WarehouseServiceImpl`.
- **Controller & Security**:
  - `POST /api/admin/products/upload-image` (bảo vệ bởi role `ADMIN`, chấp nhận `multipart/form-data`, kiểm tra định dạng ảnh JPG/PNG/WEBP/GIF và dung lượng <= 5MB).
  - `GET /api/uploads/products/{filename}` (`ProductImageController`, `permitAll` trong `SecurityConfig` để thẻ `<img>` tải ảnh trực tiếp, có chống path traversal).
  - `GlobalExceptionHandler`: xử lý `MaxUploadSizeExceededException`.
- **Frontend**:
  - `src/api/client.js`: hỗ trợ gửi `FormData`, thêm `uploadProductImage(file)`.
  - `src/utils/productImage.js`: helper resolve URL và render thumbnail/placeholder.
  - `src/styles/main.css`: style thumbnail, media cell và khung upload + xem trước.
  - Trang Admin: `AdminDataPages.js` (Sản phẩm, Tồn kho, Chi tiết hóa đơn), `AdminAccountReportPages.js` (Báo cáo bán chạy & tồn kho).
  - Trang Bán hàng: `SaleOrderPage.js` (Danh sách sản phẩm POS, giỏ hàng, hóa đơn vừa xuất), `SaleDashboardPage.js`, `OrderHistoryPage.js`, `CustomerPage.js`.
  - Trang Kho: `WarehouseInventoryPage.js`, `WarehouseReceiptPage.js`, `WarehouseDashboardPage.js`, `WarehouseTransactionPage.js`.

## Kết quả xác minh
- Backend compile & test-compile: `mvn -o test-compile` thành công.
- Frontend production build: `npm run build` thành công.
