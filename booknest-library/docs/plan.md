# Kế hoạch và cách kiểm

1. **Chuẩn bị Git và tài liệu**
   - Kiểm: commit đầu là starter-kit nguyên trạng; có quy ước, đặc tả, kế hoạch.

2. **Backend 4.1**
   - Sửa lọc/tìm, memberId, nhận sách.
   - Kiểm: compileJava; gọi API `harry`, ` Clean Code `, memberId sai/không tồn tại, nhận đúng/ngoài khoảng.

3. **Backend 4.2**
   - Thêm RenewalLog, gia hạn, tính phạt/quota/history.
   - Kiểm: compileJava; gọi extraDays sai, gia hạn chưa quá hạn/quá hạn, quota 10, lần 3, xem history.

4. **Backend 4.3**
   - Thêm trả sách, điểm, phí hỏng nhẹ, báo cáo.
   - Kiểm: compileJava; gọi trả GOOD/MINOR_DAMAGE, condition sai, báo cáo đúng/sai tham số.

5. **Frontend**
   - Thêm bộ lọc member, nút nhận/gia hạn/trả, history và báo cáo.
   - Kiểm: `npm run build`, dùng browser/API thật để kiểm tra dữ liệu sau tải lại.

6. **Chạy thật và bàn giao**
   - Nạp init.sql, chạy backend, gọi API, ghi evidence vào submission.md.
   - Kiểm: `git diff --stat`, `git status`, không có `.env/build/node_modules` trong commit.
