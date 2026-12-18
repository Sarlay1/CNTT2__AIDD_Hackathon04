# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 04
- **Họ và tên:** (chưa cung cấp)
- **Lớp:** (chưa cung cấp)
- **Link repository GitHub:**
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 17 toolchain (máy chạy Java 23), Node.js 24.18.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp trả sách bị hỏng nhẹ (mục 4.3):

```text
- booknest-library/docs/project-conventions.md
- booknest-library/docs/specification.md
- booknest-library/docs/plan.md
- Quyết định hỏng nhẹ nằm trong docs/specification.md, mục 4.3.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm sách, lọc theo thành viên, nhận sách)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: tìm `harry`, tìm có khoảng trắng ở đầu, lọc thành viên kết hợp trạng thái, `memberId` sai, nhận sách chưa tới ngày, nhận sách hết hạn giữ, phiếu không tồn tại).

```shell
cd backend
.\gradlew.bat test
```

```text
JUnit 10/10 tests passed:
- listLoans(null, "  harry  ", "1") -> loan #1
- listLoans(null, null, "1.5") -> HTTP 400
- pickUpLoan(#1), borrowDate=2026-12-20, TODAY=2026-12-22 -> BORROWED

Không gọi được API HTTP thật vì .env hiện có mật khẩu root MySQL không khớp
(mysql.exe trả Access denied for user 'root'@'localhost').
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Ghi các ca: gia hạn phiếu chưa quá hạn, phiếu quá hạn 1–3 ngày, quá hạn 4–5 ngày, quá hạn trên 5 ngày, vượt hạn mức 10 ngày của thành viên, gia hạn lần 3, `extraDays` sai, xem lịch sử.

```shell
cd backend
.\gradlew.bat test
```

```text
JUnit 10/10 tests passed:
- usedDays=7 + extraDays=3 -> được phép (đạt đúng 10 ngày)
- oldDueDate=2026-12-26, newDueDate=2026-12-29 -> history ghi đúng old/new
- 5 ngày trễ, dailyFine=4.000 -> 28.000
- phiếu RESERVED gia hạn -> HTTP 409

Không gọi được API HTTP thật vì mật khẩu root MySQL trong .env không khớp.
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả sách và báo cáo)

Ghi các ca: trả đúng hạn (cộng điểm), trả trễ 1–3 ngày, trả trễ từ 4 ngày, phạt chạm trần giá sách, điểm về 0, `condition` sai, trả phiếu chưa nhận sách, trả sách hỏng nhẹ (theo quyết định của bạn), báo cáo một khoảng ngày, báo cáo sai tham số.

```shell
cd backend
.\gradlew.bat test
```

```text
JUnit 10/10 tests passed:
- GOOD, trả đúng hạn -> pointsChange=10, points 40 -> 50
- MINOR_DAMAGE, giá 79.000 -> damageFee=7.900, pointsChange=0
- condition="BROKEN" -> HTTP 400
- báo cáo 2026-12-01 -> 2026-12-21 -> returnedCount=1,
  lateCount=1, totalFine=56.000

Không gọi được API HTTP thật vì mật khẩu root MySQL trong .env không khớp.
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `if (usedDays + extraDays >= MEMBER_RENEWAL_DAY_QUOTA)` | Dùng `>=` nên từ chối cả trường hợp tổng bằng 10. Với dữ liệu mẫu, thành viên 3 có phiếu #9 renewedDays=7; gia hạn #10 thêm 3 ngày phải được (tổng 10), nhưng mã từ chối 409. | Đổi điều kiện thành `>` để chỉ chặn khi tổng vượt 10. |
| 2 | `log.setOldDueDate(loan.getDueDate())` đặt sau `loan.setDueDate(newDueDate)` | Hạn trả cũ bị ghi thành hạn mới. Ví dụ #5 old due 2026-12-24, gia hạn 3 ngày thành 2026-12-27; lịch sử ghi oldDueDate=2026-12-27 thay vì 2026-12-24. | Lưu `oldDueDate` trước khi mutate loan, rồi `log.setOldDueDate(oldDueDate)`. |
| 3 | `renewLoan` không kiểm tra `loan.getStatus()` | Phiếu RESERVED/RETURNED/CANCELLED vẫn có thể gia hạn. Ví dụ #1 RESERVED gia hạn 3 ngày sẽ đổi dueDate và tạo history, nhưng quy tắc chỉ cho BORROWED. | Kiểm tra `loan.getStatus() != LoanStatus.BORROWED` rồi trả 409. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
git log --oneline
3a81b04 feat: add React workflows and project docs
c3564c1 feat: complete backend loan workflows
1581d6e chore: add unchanged starter kit

git diff --stat 1581d6e HEAD
15 files changed, 873 insertions(+), 24 deletions(-)

git status
clean (sau commit code; submission.md còn được commit ở bước bàn giao)

npm run build
vite v5.4.21 building for production...
✓ 32 modules transformed.
✓ built in 1.15s
```

Nhận xét phạm vi: các thay đổi nằm trong backend, database/init.sql, frontend và docs; không sửa .env, build, node_modules hoặc sample-agent.diff.
