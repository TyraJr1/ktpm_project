# Traceability Matrix — `report_KTPM_chương_1-2-3_ck (t).docx`

Tất cả **48 Use Case** trong Chương III (Bảng 3.4–3.51), 8 sơ đồ hoạt động (Hình 3.5–3.12), 17 bảng dữ liệu (Bảng 3.52–3.68) và 3 kịch bản đồng thời/an toàn giao dịch (`BH-01..08`, `NH-01..08`, `KK-01..08`) đã được ánh xạ đầy đủ vào Backend, Frontend và Test.

| Nhóm UC | Mã Use Case | Actor | API chính | Service | UI | Trạng thái |
|---|---|---|---|---|---|---|
| Dùng chung | `UC-DC01` Đăng nhập | MANAGER, SALES, WAREHOUSE | `POST /api/auth/login` | `AuthenticationServiceImpl` | `LoginPage.js`, `authStore.js` | DONE |
| Dùng chung | `UC-DC02` Đăng xuất | Cả 3 vai trò | `POST /api/auth/logout` | `AuthenticationServiceImpl` | `ShellBase.js` | DONE |
| Dùng chung | `UC-DC03` Đổi mật khẩu cá nhân | Cả 3 vai trò | `POST /api/auth/change-password` | `AuthenticationServiceImpl` | `ChangePasswordPage.js`, `routeGuard.js` | DONE |
| Dùng chung | `UC-DC04` Xem tổng quan theo vai trò | Cả 3 vai trò | `GET /api/{admin,sales,warehouse}/dashboard` | `AdminDashboardService`, `SalesOrderService`, `WarehouseService` | `AdminDashboardPage`, `SaleDashboardPage`, `WarehouseDashboardPage` | DONE |
| Dùng chung | `UC-DC05` Tra cứu sản phẩm | Cả 3 vai trò | `GET /api/{admin,sales,warehouse}/products` | `AdminCatalogService`, `SalesOrderService`, `WarehouseService` | `AdminDataPages`, `SaleOrderPage`, `WarehouseInventoryPage` | DONE |
| Dùng chung | `UC-DC06` Tra cứu hóa đơn | MANAGER, SALES | `GET /api/{admin,sales}/invoices/**` | `InvoiceQueryServiceImpl` | `AdminDataPages`, `OrderHistoryPage` | DONE |
| Dùng chung | `UC-DC07` Tra cứu nhà cung cấp | MANAGER, WAREHOUSE | `GET /api/{admin,warehouse}/suppliers` | `AdminCatalogService`, `WarehouseService` | `AdminDataPages`, `WarehouseSupplierPage` | DONE |
| Quản lý | `UC-QL01.01..07` Tài khoản | MANAGER | `/api/admin/accounts/**` | `AdminAccountServiceImpl` | `AdminAccountReportPages` | DONE |
| Quản lý | `UC-QL02.01..05` Danh mục | MANAGER | `/api/admin/categories/**` | `AdminCatalogServiceImpl` | `AdminDataPages` | DONE |
| Quản lý | `UC-QL03.01..04` Sản phẩm & ảnh | MANAGER | `/api/admin/products/**`, `/api/uploads/**` | `AdminCatalogServiceImpl`, `ProductImageStorageServiceImpl` | `AdminDataPages` | DONE |
| Quản lý | `UC-QL04.01..04` Nhà cung cấp | MANAGER | `/api/admin/suppliers/**` | `AdminCatalogServiceImpl` | `AdminDataPages` | DONE |
| Quản lý | `UC-QL05.01..02`, `UC-QL06` Báo cáo | MANAGER | `/api/admin/reports/{summary,top-products,inventory}` | `AdminReportServiceImpl` | `AdminAccountReportPages` | DONE |
| Bán hàng | `UC-BH01.01..04` Khách hàng | SALES | `/api/sales/customers/**` | `SalesCustomerServiceImpl` | `CustomerPage.js` | DONE |
| Bán hàng | `UC-BH02.01..04` POS 4 bước | SALES | `/api/sales/sale-requests/**` | `SalesOrderServiceImpl` | `SaleOrderPage.js` | DONE |
| Bán hàng | `UC-BH03` Đối soát giao dịch | SALES | `GET /api/sales/sale-requests/{code}/reconciliation`, `POST .../handover\|refunds\|cancel` | `SalesOrderServiceImpl` | `SalesReconciliationPage.js` | DONE |
| Kho | `UC-KHO01` Theo dõi tồn kho | WAREHOUSE | `GET /api/warehouse/products` | `WarehouseServiceImpl` | `WarehouseInventoryPage.js` | DONE |
| Kho | `UC-KHO02.01..03` Phiếu nhập | WAREHOUSE | `GET/POST/PUT /api/warehouse/receipts/**` | `WarehouseServiceImpl` | `WarehouseReceiptPage.js` | DONE |
| Kho | `UC-KHO03` Xác nhận nhập hàng | WAREHOUSE | `POST /api/warehouse/receipts/{id}/confirm` | `WarehouseServiceImpl` | `WarehouseReceiptPage.js` | DONE |
| Kho | `UC-KHO04` Xuất kho ngoài bán | WAREHOUSE | `POST /api/warehouse/outbound` | `WarehouseServiceImpl` | `WarehouseInventoryPage.js` | DONE |
| Kho | `UC-KHO05` Kiểm kê & Điều chỉnh | WAREHOUSE | `GET /audit/checkpoint/{id}`, `POST /audit/check`, `POST /adjustments` | `WarehouseServiceImpl` | `WarehouseAuditPage.js` | DONE |
| Kho | `UC-KHO06` Lịch sử biến động | WAREHOUSE | `GET /api/warehouse/movements` | `WarehouseServiceImpl` | `WarehouseTransactionPage.js` | DONE |
| Kho | `UC-KHO07` Xác minh yêu cầu kho | WAREHOUSE | `GET /api/warehouse/operations/**` | `WarehouseServiceImpl` | `WarehouseTransactionPage.js` | DONE |
