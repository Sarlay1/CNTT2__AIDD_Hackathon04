# Đặc tả nghiệp vụ

## Phạm vi

Làm các mục 4.1–4.3 trên Backend, MySQL và React. Không thay đổi quy tắc tạo phiếu/giới hạn 3 phiếu đang giữ của phần có sẵn.

## 4.1 Tìm, lọc và nhận sách

- Tìm `keyword` trim hai đầu, không phân biệt hoa/thường. Chuỗi chỉ có khoảng trắng là không tìm.
- `memberId` phải là số nguyên dương. Sai định dạng → 400; không tồn tại → 404.
- Các bộ lọc `status`, `keyword`, `memberId` được kết hợp.
- Nhận sách chỉ với phiếu `RESERVED`; trạng thái khác → 409.
- Chỉ nhận trong `[borrowDate, borrowDate + 2]`, dùng `TODAY`; ngoài khoảng → 409.
- Nhận sách không thay đổi `borrowDate` hoặc `dueDate`.

## 4.2 Gia hạn

- `extraDays` phải là JSON number nguyên từ 1 đến 7. Thiếu, chuỗi, số thập phân → 400.
- Chỉ gia hạn `BORROWED`; trạng thái khác → 409.
- Quá hạn 0–5 ngày được gia hạn; trên 5 → 409.
- Tối đa 2 lần gia hạn mỗi phiếu.
- Tổng `renewedDays` của mọi phiếu `BORROWED` của thành viên cộng `extraDays` không vượt 10.
- Phiếu chưa quá hạn: `newDueDate = oldDueDate + extraDays`.
- Phiếu quá hạn: `newDueDate = TODAY + extraDays`.
- Phạt trễ dùng công thức 3 ngày đầu ×1, từ ngày thứ 4 ×2, trần bằng giá sách.
- Lịch sử gia hạn lưu trong `renewal_logs`, gồm old/new due date, extra days, fine, created date.

## 4.3 Trả sách

- Chỉ trả `BORROWED`; trạng thái khác → 409.
- `condition` không bắt buộc: `GOOD` mặc định hoặc `MINOR_DAMAGE`; giá trị khác → 400.
- Phạt trễ dùng công thức chung ở mục 4.2, trần bằng giá sách.
- `GOOD`: không trễ cộng 10 điểm; trễ 1–3 không đổi; trễ từ 4 trừ 10 nhưng không xuống dưới 0.
- `MINOR_DAMAGE`: thu phí hỏng nhẹ bằng 10% giá sách, làm tròn đến VND gần nhất; không thay đổi điểm thưởng.
- Lý do quyết định hỏng nhẹ: cần thu một khoản theo giá sách để phản ánh chi phí xử lý, nhưng không trừ điểm vì đề không quy định điểm phạt cho hỏng nhẹ. Ca kiểm: sách giá 79.000, `MINOR_DAMAGE` → `damageFee = 7.900`, `pointsChange = 0`.
- Trả sách ghi `lateFine`, `damageFee`, `pointsChange`, `returnCondition`, `returnedDate`, đổi trạng thái `RETURNED`.
- Sau trả không nhận hoặc gia hạn phiếu đó.

## Báo cáo

- `from`, `to` bắt buộc, định dạng YYYY-MM-DD và phải là ngày thật; `from <= to`.
- Chỉ phiếu `RETURNED`, `returnedDate` trong khoảng cả hai đầu mút.
- Gom theo thành viên, sắp xếp memberId tăng dần.
- Cột: memberId, memberName, returnedCount, lateCount, totalFine.
- `lateCount` khi `returnedDate > dueDate`.
- `totalFine = renewalFine + lateFine`, không cộng `damageFee`.

## Ngoài phạm vi

- Không quản lý số bản còn trong kho.
- Không thêm xác thực người dùng, phân quyền hoặc lịch sử thao tác ngoài lịch sử gia hạn.
- Không đổi `TODAY` hoặc dữ liệu seed.
