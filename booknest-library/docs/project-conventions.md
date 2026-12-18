# Quy ước dự án BookNest

- Backend Java 17 / Spring Boot 3, frontend React + Vite, MySQL 8.
- API JSON trả lỗi theo `{ "error": "..." }`; mã 400 cho dữ liệu sai, 404 cho không tìm thấy, 409 cho vi phạm trạng thái/quy tắc.
- Tên lớp, hàm, biến, bảng, cột mới dùng tiếng Anh có nghĩa.
- Ngày hệ thống lấy từ `BOOKNEST_TODAY`, không dùng ngày máy.
- Tiền và điểm là số nguyên. Không dùng số thực trong tính tiền/điểm.
- Mọi thay đổi dữ liệu nghiệp vụ phải được thực hiện trong transaction.
- Không commit `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`.
- Kiểm chứng tối thiểu:
  - `backend`: `./gradlew.bat compileJava` hoặc `./gradlew compileJava`.
  - `frontend`: `npm run build`.
  - API: gọi thật bằng curl sau khi nạp `database/init.sql`.
- Không hard-code id, ngày hoặc số tiền của dữ liệu mẫu trong logic.
