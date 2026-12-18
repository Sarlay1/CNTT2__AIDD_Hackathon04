# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 04
- **Họ và tên:** Đỗ Tiến Đạt
- **Lớp:** CNTT2
- **Link repository GitHub:** https://github.com/Sarlay1/CNTT2__AIDD_Hackathon04
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 17 toolchain (máy chạy Java 23), Node.js 24.18.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

```text
- booknest-library/docs/project-conventions.md
- booknest-library/docs/specification.md
- booknest-library/docs/plan.md
- Quyết định hỏng nhẹ nằm trong docs/specification.md, mục 4.3.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm sách, lọc theo thành viên, nhận sách)

Ngày 18/12/2026, chạy Spring Boot với TODAY = 2026-12-22. API và Chrome dùng hai schema MySQL tạm riêng, mỗi schema nạp 20 phiếu từ init.sql của commit 1581d6e. Tổng cộng 19/19 nhóm kiểm tra HTTP đạt. Các đường dẫn dưới đây có tiền tố /api. Các ca thay đổi dữ liệu kiểm thử được ghi rõ bên dưới.

- GET /loans?keyword=%20%20hArRy%20 trả 200 và các phiếu #1, #6, #10, #13, #14, #20. Với keyword là ba dấu cách, nhận đủ 20 phiếu.
- GET /loans?keyword=%20Clean%20Code&status=RESERVED&memberId=2 trả 200, chỉ có #2. memberId=1.5 trả 400, memberId=9999 trả 404.
- POST /loans/4/pickup trả 200, BORROWED, giữ ngày mượn 2026-12-20 và hạn trả 2027-01-03. Phiếu #2 chưa đến ngày, #3 hết hạn giữ và #5 đang mượn đều trả 409. Phiếu #9999 trả 404.

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Gọi POST /loans/{id}/renew với JSON dạng `{"extraDays":3}`.

- #10 đã có 7 ngày gia hạn trên phiếu khác của cùng thành viên. Thêm 4 ngày trả 409, thêm 3 ngày trả 200, phạt 0. GET /loans/10 trả lịch sử khớp phản hồi gia hạn, từ 2026-12-26 đến 2026-12-29, thực hiện ngày 2026-12-22. MySQL có 1 dòng renewal_logs cho #10.
- #6 trễ 3 ngày, thêm 7 ngày trả 200, hạn mới 2026-12-29, phạt 15.000 đồng.
- Đặt hạn #11 thành 2026-12-17 để thử trễ 5 ngày. Thêm 2 ngày trả 200, hạn mới 2026-12-24, phạt 56.000 đồng.
- Thêm 1 ngày cho #7 trễ trên 5 ngày, #9 gia hạn lần ba và #1 đang đặt giữ đều trả 409. Phiếu #9999 trả 404.
- #5 với extraDays là chuỗi "3", 2.5, 0, 8, null hoặc thiếu trường đều trả 400.

## 4. Bằng chứng chạy thật – mục 4.3 (Trả sách và báo cáo)

Gọi POST /loans/{id}/return. Các ca trả thành công nhận 200, RETURNED và ngày trả 2026-12-22.

- #8 phạt chạm trần 79.000 đồng, điểm từ 25 xuống 15. #7 phạt 33.000 đồng, điểm từ 8 về 0. Sau đó #20 trả đúng hạn với tình trạng mặc định, điểm từ 0 lên 10.
- Đặt lại hạn #6 thành 2026-12-20 để thử trễ 2 ngày. Phạt 10.000 đồng, giữ 15 điểm.
- #5 với condition là BROKEN trả 400. #1 chưa nhận trả 409, #9999 trả 404.
- Đổi sách của #5 sang sách số 1 giá 79.000 đồng. MINOR_DAMAGE thu 7.900 đồng, điểm thay đổi 0. Gia hạn hoặc nhận lại #5 đều trả 409.
- GET /reports/member-returns?from=2026-12-01&to=2026-12-21 trả 200, các thành viên theo thứ tự 1, 2, 3, 4. Thành viên 3 trả 1 phiếu, trễ 1, tổng phạt 56.000 đồng. Thiếu ngày kết thúc, ngày 2026-02-30 hoặc khoảng ngày đảo ngược đều trả 400.

### Kiểm tra giao diện trên Chrome

Bản build hiển thị 20 phiếu. Tìm "  hArRy  " còn 6 phiếu, chọn thành viên 1 còn 2, chọn RESERVED còn #1. Nhận #1, chuyển bộ lọc sang BORROWED và gia hạn 1 ngày, hạn trả đổi từ 2027-01-05 sang 2027-01-06. Sau khi trả và tải lại trang, #1 hiển thị Đã trả và mở lại được lịch sử gia hạn. Báo cáo hiển thị 56.000 đồng cho thành viên 3. Console không ghi lỗi.

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `if (usedDays + extraDays >= MEMBER_RENEWAL_DAY_QUOTA)` | Dùng `>=` nên từ chối cả trường hợp tổng bằng 10. Với dữ liệu mẫu, thành viên 3 có phiếu #9 renewedDays=7; gia hạn #10 thêm 3 ngày phải được (tổng 10), nhưng mã từ chối 409. | Đổi điều kiện thành `>` để chỉ chặn khi tổng vượt 10. |
| 2 | `log.setOldDueDate(loan.getDueDate())` đặt sau `loan.setDueDate(newDueDate)` | Hạn trả cũ bị ghi thành hạn mới. Ví dụ #5 old due 2026-12-24, gia hạn 3 ngày thành 2026-12-27; lịch sử ghi oldDueDate=2026-12-27 thay vì 2026-12-24. | Lưu `oldDueDate` trước khi mutate loan, rồi `log.setOldDueDate(oldDueDate)`. |
| 3 | `renewLoan` không kiểm tra `loan.getStatus()` | Phiếu RESERVED/RETURNED/CANCELLED vẫn có thể gia hạn. Ví dụ #1 RESERVED gia hạn 3 ngày sẽ đổi dueDate và tạo history, nhưng quy tắc chỉ cho BORROWED. | Kiểm tra `loan.getStatus() != LoanStatus.BORROWED` rồi trả 409. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Kết quả trước commit cập nhật phiếu nộp bài.

```text
git log --oneline
91605de chore: ignore compiled backend files
9d89823 docs: finalize git evidence
0d18fc5 docs: record verification evidence
3a81b04 feat: add React workflows and project docs
c3564c1 feat: complete backend loan workflows
1581d6e chore: add unchanged starter kit

git diff --stat 1581d6e HEAD
 booknest-library/.gitignore                        |   1 +
 .../com/booknest/controller/LoanController.java    |  40 +++-
 .../com/booknest/controller/ReportController.java  |  25 +++
 .../main/java/com/booknest/model/RenewalLog.java   |  51 +++++
 .../com/booknest/repository/LoanRepository.java    |   6 +
 .../booknest/repository/RenewalLogRepository.java  |   9 +
 .../java/com/booknest/service/LoanService.java     | 200 ++++++++++++++++++-
 .../java/com/booknest/service/LoanServiceTest.java | 214 +++++++++++++++++++++
 booknest-library/database/init.sql                 |  11 ++
 booknest-library/docs/plan.md                      |  24 +++
 booknest-library/docs/project-conventions.md       |  14 ++
 booknest-library/docs/specification.md             |  52 +++++
 booknest-library/frontend/src/App.jsx              | 140 +++++++++++++-
 booknest-library/frontend/src/api/loansApi.js      |  38 +++-
 booknest-library/frontend/src/styles.css           |   2 +
 submission.md                                      |  71 +++++--
 16 files changed, 874 insertions(+), 24 deletions(-)

git status -sb
## main
 M submission.md

backend> .\gradlew.bat bootJar test --offline --rerun-tasks --no-daemon
BUILD SUCCESSFUL in 18s
JUnit 10/10, 0 lỗi, 0 bỏ qua

frontend> npm run build
vite v5.4.21 building for production...
✓ 32 modules transformed.
✓ built in 736ms
```

Thay đổi tập trung vào backend, bảng lịch sử trong database/init.sql, React, tài liệu và phiếu nộp bài. Đã thêm backend/bin/ vào .gitignore để loại tệp biên dịch. Git bỏ qua .env và các thư mục build. sample-agent.diff giữ nguyên.
