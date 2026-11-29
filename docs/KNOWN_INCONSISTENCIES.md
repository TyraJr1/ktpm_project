# Known Inconsistencies & Document Notes

## Các vấn đề trong tài liệu đặc tả cũ đã được giải quyết trong `report_KTPM_chương_1-2-3_ck (t).docx`

Tài liệu `report_KTPM_chương_1-2-3_ck (t).docx` (Chương I–III) đã giải quyết dứt điểm toàn bộ các mâu thuẫn từng mở ở bản cũ (`up(tam).docx`), bao gồm:
- Xác nhận rõ kiến trúc **Java + Spring Boot + Spring MVC + Spring Security + JWT + RBAC + BCrypt + MySQL InnoDB**.
- Chốt 3 mã vai trò chuẩn: `MANAGER`, `SALES`, `WAREHOUSE`.
- Bổ sung nhóm Use Case dùng chung (`UC-DC01..07`) và đầy đủ 48 Use Case chuẩn hóa (`UC-QL*`, `UC-BH*`, `UC-KHO*`), tách bạch `UC-KHO05` (kiểm kê theo `stock_version`) và `UC-KHO07` (xác minh yêu cầu).
- Xác định rõ lược đồ 17 bảng, 31 khóa ngoại đơn (`Bảng 3.52`–`3.68`), cơ chế thu hồi phiên `user_sessions` + `auth_version`, quy định chuẩn hóa `customers.normalized_phone`, và chính sách hóa đơn 0 đồng / múi giờ Việt Nam.

## Ghi nhận duy nhất còn lại giữa Chương I–III và Chương IV–VI trong file `.docx`

- **Quan sát**: Chương I–III trong `report_KTPM_chương_1-2-3_ck (t).docx` đã được viết mới hoàn chỉnh theo thiết kế 17 bảng / 48 Use Case / bảo mật nâng cao, trong khi Chương IV–VI (ảnh chụp màn hình minh họa & bảng kết luận cài đặt cũ) vẫn còn giữ nội dung của phiên bản 11 bảng trước đây.
- **Cách xử lý**: Toàn bộ mã nguồn (`V4`/`V5`, Backend, Frontend, Tests) bám sát **Chương I–III** là nguồn đặc tả có hiệu lực cao nhất, không quay ngược lại schema 11 bảng ở phần minh họa Chương IV.
