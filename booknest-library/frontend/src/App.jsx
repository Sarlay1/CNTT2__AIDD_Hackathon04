import { useEffect, useState } from "react";
import {
  createLoan,
  fetchBooks,
  fetchHealth,
  fetchLoanDetail,
  fetchLoans,
  fetchMemberReturns,
  fetchMembers,
  pickUpLoan,
  renewLoan,
  returnLoan,
} from "./api/loansApi";

const INITIAL_FORM = {
  memberId: "1",
  bookId: "1",
  borrowDate: "2026-12-24",
};

const STATUS_LABELS = {
  RESERVED: "Đã đặt",
  BORROWED: "Đang mượn",
  RETURNED: "Đã trả",
  CANCELLED: "Đã huỷ",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [books, setBooks] = useState([]);
  const [members, setMembers] = useState([]);
  const [loans, setLoans] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", keyword: "", memberId: "" });
  const [banner, setBanner] = useState(null);
  const [renewDays, setRenewDays] = useState({});
  const [returnConditions, setReturnConditions] = useState({});
  const [history, setHistory] = useState(null);
  const [reportRange, setReportRange] = useState({ from: "2026-12-01", to: "2026-12-21" });
  const [reportRows, setReportRows] = useState([]);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, loansData, membersData] = await Promise.all([
        fetchHealth(),
        fetchLoans(nextFilters),
        fetchMembers(),
      ]);
      setToday(healthData.today);
      setLoans(loansData.loans);
      setMembers(membersData.members);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchBooks()
      .then((data) => setBooks(data.books))
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createLoan({ ...form, memberId: Number(form.memberId), bookId: Number(form.bookId) });
      setBanner({ type: "ok", text: `Đã tạo phiếu mượn #${data.loan.id}, hạn trả ${data.loan.dueDate}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  async function handleAction(action, successText) {
    try {
      const data = await action();
      setBanner({ type: "ok", text: successText(data) });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function showHistory(id) {
    try {
      const data = await fetchLoanDetail(id);
      setHistory({ loanId: id, history: data.history });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleReport(event) {
    event.preventDefault();
    try {
      const data = await fetchMemberReturns(reportRange.from, reportRange.to);
      setReportRows(data.rows);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  return (
    <div>
      <h1>BookNest</h1>
      <div className="meta">Quản lý mượn sách thư viện · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo phiếu mượn (đặt giữ sách)</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.memberId} onChange={(e) => setForm({ ...form, memberId: e.target.value })}>
            {members.map((member) => (
              <option key={member.id} value={member.id}>
                {member.fullName} ({member.points} điểm)
              </option>
            ))}
          </select>
          <select value={form.bookId} onChange={(e) => setForm({ ...form, bookId: e.target.value })}>
            {books.map((book) => (
              <option key={book.id} value={book.id}>
                {book.title}
              </option>
            ))}
          </select>
          <label>
            Ngày hẹn lấy <input type="date" value={form.borrowDate} onChange={(e) => setForm({ ...form, borrowDate: e.target.value })} />
          </label>
          <button type="submit">Tạo phiếu</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.memberId} onChange={(e) => changeFilter("memberId", e.target.value)}>
            <option value="">Tất cả thành viên</option>
            {members.map((member) => (
              <option key={member.id} value={member.id}>{member.fullName}</option>
            ))}
          </select>
          <input
            placeholder="Tìm theo tên sách"
            value={filters.keyword}
            onChange={(e) => changeFilter("keyword", e.target.value)}
          />
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Sách</th><th>Thành viên</th><th>Ngày mượn</th><th>Hạn trả</th><th>Phạt</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {loans.map((loan) => (
              <tr key={loan.id}>
                <td>{loan.id}</td>
                <td>{loan.book?.title}</td>
                <td>{loan.member?.fullName}</td>
                <td>{loan.borrowDate}</td>
                <td>{loan.dueDate}</td>
                <td>{money(loan.renewalFine + loan.lateFine)}</td>
                <td>{STATUS_LABELS[loan.status] || loan.status}</td>
                <td>
                  {loan.status === "RESERVED" && (
                    <button
                      className="secondary"
                      onClick={() => handleAction(
                        () => pickUpLoan(loan.id),
                        () => `Đã nhận sách phiếu #${loan.id}`
                      )}
                    >Nhận sách</button>
                  )}
                  {loan.status === "BORROWED" && (
                    <>
                      <input
                        className="tiny"
                        type="number"
                        min="1"
                        max="7"
                        value={renewDays[loan.id] || 1}
                        onChange={(e) => setRenewDays({ ...renewDays, [loan.id]: e.target.value })}
                      />
                      <button
                        className="secondary"
                        onClick={() => handleAction(
                          () => renewLoan(loan.id, Number(renewDays[loan.id] || 1)),
                          (data) => `Đã gia hạn #${loan.id}, phạt ${money(data.fine)}`
                        )}
                      >Gia hạn</button>
                      <select
                        value={returnConditions[loan.id] || "GOOD"}
                        onChange={(e) => setReturnConditions({ ...returnConditions, [loan.id]: e.target.value })}
                      >
                        <option value="GOOD">Bình thường</option>
                        <option value="MINOR_DAMAGE">Hỏng nhẹ</option>
                      </select>
                      <button
                        onClick={() => handleAction(
                          () => returnLoan(loan.id, returnConditions[loan.id] || "GOOD"),
                          (data) => `Đã trả #${loan.id}, đổi điểm ${data.loan.pointsChange}`
                        )}
                      >Trả sách</button>
                    </>
                  )}
                  <button className="secondary" onClick={() => showHistory(loan.id)}>Lịch sử</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {history && (
        <div className="card">
          <h3>Lịch sử gia hạn phiếu #{history.loanId}</h3>
          {history.history.length === 0 ? <p>Chưa có lịch sử gia hạn.</p> : (
            <table>
              <thead><tr><th>Hạn cũ</th><th>Hạn mới</th><th>Số ngày</th><th>Phạt</th><th>Ngày thực hiện</th></tr></thead>
              <tbody>
                {history.history.map((item) => (
                  <tr key={item.id}>
                    <td>{item.oldDueDate}</td><td>{item.newDueDate}</td><td>{item.extraDays}</td>
                    <td>{money(item.fine)}</td><td>{item.createdAt}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <h3>Báo cáo trả sách theo thành viên</h3>
        <form className="filter-row" onSubmit={handleReport}>
          <input type="date" value={reportRange.from} onChange={(e) => setReportRange({ ...reportRange, from: e.target.value })} />
          <input type="date" value={reportRange.to} onChange={(e) => setReportRange({ ...reportRange, to: e.target.value })} />
          <button type="submit">Xem báo cáo</button>
        </form>
        <table>
          <thead><tr><th>Mã</th><th>Thành viên</th><th>Số phiếu trả</th><th>Phiếu trễ</th><th>Tổng phạt</th></tr></thead>
          <tbody>
            {reportRows.map((row) => (
              <tr key={row.memberId}>
                <td>{row.memberId}</td><td>{row.memberName}</td><td>{row.returnedCount}</td>
                <td>{row.lateCount}</td><td>{money(row.totalFine)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
