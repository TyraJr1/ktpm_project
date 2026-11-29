# Report Baseline

## Nguồn đặc tả chính thức

- Trạng thái: `ALIGNED — AUTHORITATIVE SPEC (CHAPTERS I–III)`.
- Tài liệu nguồn duy nhất: `report_KTPM_chương_1-2-3_ck (t).docx`.
- Phạm vi đặc tả có hiệu lực: Toàn bộ **Chương I, Chương II và Chương III** (mục tiêu, kiến trúc, bảo mật, Bảng 2.1–2.8, 48 Use Case, 8 Activity Diagram, 17 bảng / 31 FK Bảng 3.52–3.68, 12 nhóm UI Hình 3.15–3.27 và 3 Sequence Diagram Hình 3.28–3.30).
- Lưu ý: Chương IV–VI trong tài liệu Word hiện chứa phần minh họa/tổng hợp từ phiên bản cũ trước khi đồng bộ. Mọi triển khai hệ thống bám sát **Chương I–III**.

## Tên đề tài

**HỆ THỐNG QUẢN LÝ BÁN HÀNG CHO CỬA HÀNG VĂN PHÒNG PHẨM**

## Vai trò nội bộ & Phân quyền (RBAC)

| Vai trò hệ thống | Tên gọi | Phạm vi quyền hạn |
|---|---|---|
| `MANAGER` | Quản lý (Quản trị viên) | Đăng nhập/đăng xuất/đổi mật khẩu cá nhân, xem tổng quan quản trị, quản trị tài khoản (không tự sửa MK người khác, chỉ sinh mật khẩu tạm; bảo vệ MANAGER cuối cùng), quản trị danh mục/sản phẩm/nhà cung cấp, xem tồn kho & hóa đơn (chỉ đọc), xem 3 nhóm báo cáo (doanh thu & số hóa đơn, sản phẩm bán chạy, tồn hiện tại). **Không** xác nhận bán, nhập, xuất hay điều chỉnh tồn thay nhân viên. |
| `SALES` | Nhân viên bán hàng | Đăng nhập/đăng xuất/đổi mật khẩu cá nhân, xem tổng quan bán hàng, tra cứu sản phẩm đang kinh doanh (`ACTIVE`), quản lý hồ sơ khách hàng & lịch sử mua (không xóa khách hàng), bán hàng 4 bước (`Lập giỏ → Chốt sale_requests → Xác minh payment_events → Xác nhận bán`), đối soát giao dịch (`UC-BH03`), tra cứu hóa đơn hoàn tất. |
| `WAREHOUSE` | Nhân viên kho | Đăng nhập/đăng xuất/đổi mật khẩu cá nhân, xem tổng quan kho, tra cứu toàn bộ sản phẩm (gồm `INACTIVE`), tra cứu nhà cung cấp (chỉ đọc), lập/sửa phiếu nhập `PENDING` (`UC-KHO02`), xác nhận nhập hàng `CONFIRMED` (`UC-KHO03`), xuất kho ngoài bán hàng (`UC-KHO04`), kiểm kê & điều chỉnh theo `stock_version` (`UC-KHO05`), lịch sử biến động (`UC-KHO06`) và xác minh kết quả yêu cầu kho (`UC-KHO07`). |

## Kiến trúc & Bảo mật

```text
Frontend (Vite JS) ──REST/JSON──► Spring MVC Controller ──► Service (Transaction/RBAC) ──► Repository (JPA/For Update) ──► MySQL (InnoDB)
```

- **Xác thực & Phiên**: `POST /api/auth/login` tạo phiên `user_sessions` (`id = CHAR(36)`) và cấp JWT có các claim `sid`, `userId`, `username`, `role`, `ver` (`auth_version`), `mcp` (`must_change_password`).
- **Kiểm soát mọi request**: `JwtAuthenticationFilter` kiểm tra chữ ký/hạn JWT, `user_sessions.revoked_at IS NULL`, `expires_at > NOW()`, `users.status = 'ACTIVE'`, khớp `auth_version` + `role`, và chặn bằng `403 PASSWORD_CHANGE_REQUIRED` nếu `must_change_password = TRUE` trên mọi API ngoài `/api/auth/change-password`, `/api/auth/logout`, `/api/auth/me` (và GET ảnh `/api/uploads/**`).
- **Thu hồi phiên**: Khi đăng xuất (`UC-DC02`), tự đổi mật khẩu (`UC-DC03`), khóa tài khoản (`UC-QL01.05`), đổi vai trò (`UC-QL01.04`) hoặc đặt lại mật khẩu tạm (`UC-QL01.06`).
- **Mật khẩu**: BCrypt 1 chiều; không ghi mật khẩu rõ, token, mã băm hay dữ liệu thẻ nhạy cảm (PAN/CVV/PIN) vào DB hoặc nhật ký.
- **Chống xung đột & ghi nhận trùng**: `SELECT ... FOR UPDATE` khóa sản phẩm theo `id` tăng dần; `row_version` chống ghi đè danh mục/tài khoản/phiếu chờ; `stock_version` chống lỗi ABA khi kiểm kê; `operation_requests` + `audit_logs` đảm bảo idempotency và truy vết.

## Phạm vi ngoài đồ án

Không triển khai đa chi nhánh, web thương mại điện tử cho khách hàng/NCC đăng nhập, vận chuyển, thanh toán trực tuyến/hỗn hợp nhiều phương thức, VAT/chiết khấu/công nợ/khuyến mãi, hóa đơn điện tử thuế, đổi trả sau bán, AI dự báo, Microservices, Redis/Kafka hoặc xuất Excel/PDF.
