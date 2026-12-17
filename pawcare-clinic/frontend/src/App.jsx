import { useCallback, useEffect, useState } from "react";

const INITIAL_FORM = {
  petName: "",
  ownerName: "",
  kennelType: "SMALL",
  checkInDate: "2026-12-24",
  nights: 2,
};

async function apiFetch(path, options = {}) {
  const res = await fetch(path, {
    headers: { "Content-Type": "application/json" },
    ...options,
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `HTTP ${res.status}`);
  }
  return data;
}

export default function App() {
  const [today, setToday] = useState("...");
  const [stays, setStays] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [statusFilter, setStatusFilter] = useState("");
  const [petNameFilter, setPetNameFilter] = useState("");
  const [reportDate, setReportDate] = useState("2026-12-26");
  const [report, setReport] = useState(null);
  const [banner, setBanner] = useState(null);
  const [history, setHistory] = useState({});
  const [openHistoryId, setOpenHistoryId] = useState(null);
  const [rescheduleModal, setRescheduleModal] = useState(null);
  const [rescheduleDate, setRescheduleDate] = useState("");
  const [completeModal, setCompleteModal] = useState(null);
  const [loyaltyCode, setLoyaltyCode] = useState("");

  const notify = (type, text) => setBanner({ type, text });

  const loadStays = useCallback(async () => {
    const params = new URLSearchParams();
    if (petNameFilter.trim()) params.set("petName", petNameFilter.trim());
    if (statusFilter) params.set("status", statusFilter);
    const qs = params.toString();
    try {
      const data = await apiFetch(`/api/stays${qs ? `?${qs}` : ""}`);
      setStays(data);
    } catch (err) {
      notify("err", `Không tải được danh sách đơn: ${err.message}`);
    }
  }, [petNameFilter, statusFilter]);

  useEffect(() => {
    fetch("/api/health")
      .then((res) => res.json())
      .then((data) => setToday(data.today || "2026-12-20"))
      .catch(() => notify("err", "Chưa kết nối được Backend tại cổng 8080."));
  }, []);

  useEffect(() => {
    loadStays();
  }, [loadStays]);

  async function handleCreate(e) {
    e.preventDefault();
    try {
      await apiFetch("/api/stays", {
        method: "POST",
        body: JSON.stringify({
          petName: form.petName,
          ownerName: form.ownerName,
          kennelType: form.kennelType,
          checkInDate: form.checkInDate,
          nights: Number(form.nights),
        }),
      });
      notify("ok", "Tạo đơn lưu trú thành công.");
      setForm(INITIAL_FORM);
      loadStays();
    } catch (err) {
      notify("err", `Tạo đơn thất bại: ${err.message}`);
    }
  }

  async function handleCancel(stay) {
    if (!window.confirm(`Huỷ đơn #${stay.id} (${stay.petName})?`)) return;
    try {
      await apiFetch(`/api/stays/${stay.id}/cancel`, { method: "POST" });
      notify("ok", `Đã huỷ đơn #${stay.id}.`);
      loadStays();
    } catch (err) {
      notify("err", `Huỷ đơn thất bại: ${err.message}`);
    }
  }

  function openReschedule(stay) {
    setRescheduleModal(stay);
    setRescheduleDate("");
  }

  async function submitReschedule(e) {
    e.preventDefault();
    const stay = rescheduleModal;
    try {
      const result = await apiFetch(`/api/stays/${stay.id}/reschedule`, {
        method: "POST",
        body: JSON.stringify({ newCheckInDate: rescheduleDate }),
      });
      notify(
        "ok",
        `Đổi lịch đơn #${stay.id} thành công. Phí lần này: ${result.fee.toLocaleString("vi-VN")} VND.`
      );
      setRescheduleModal(null);
      loadStays();
    } catch (err) {
      notify("err", `Đổi lịch thất bại: ${err.message}`);
    }
  }

  function openComplete(stay) {
    setCompleteModal(stay);
    setLoyaltyCode("");
  }

  async function submitComplete(e) {
    e.preventDefault();
    const stay = completeModal;
    try {
      const body = loyaltyCode.trim() ? { loyaltyCode: loyaltyCode.trim() } : {};
      const updated = await apiFetch(`/api/stays/${stay.id}/complete`, {
        method: "POST",
        body: JSON.stringify(body),
      });
      notify(
        "ok",
        `Hoàn tất đơn #${stay.id}. Giảm giá: ${updated.discount.toLocaleString("vi-VN")} VND, thực thu: ${updated.finalAmount.toLocaleString("vi-VN")} VND.`
      );
      setCompleteModal(null);
      loadStays();
    } catch (err) {
      notify("err", `Hoàn tất đơn thất bại: ${err.message}`);
    }
  }

  async function toggleHistory(stayId) {
    if (openHistoryId === stayId) {
      setOpenHistoryId(null);
      return;
    }
    setOpenHistoryId(stayId);
    if (!history[stayId]) {
      try {
        const logs = await apiFetch(`/api/stays/${stayId}/history`);
        setHistory((prev) => ({ ...prev, [stayId]: logs }));
      } catch (err) {
        notify("err", `Không tải được lịch sử đổi lịch: ${err.message}`);
      }
    }
  }

  async function loadReport() {
    try {
      const data = await apiFetch(`/api/reports/daily?date=${reportDate}`);
      setReport(data);
    } catch (err) {
      setReport(null);
      notify("err", `Không tải được báo cáo: ${err.message}`);
    }
  }

  return (
    <div>
      <h1>PawCare - Quản lý lịch lưu trú thú cưng</h1>
      <div className="meta">Ngày hệ thống (TODAY): {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn lưu trú mới</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <input
            placeholder="Tên thú cưng"
            value={form.petName}
            onChange={(e) => setForm({ ...form, petName: e.target.value })}
            required
          />
          <input
            placeholder="Tên chủ nuôi"
            value={form.ownerName}
            onChange={(e) => setForm({ ...form, ownerName: e.target.value })}
            required
          />
          <select
            value={form.kennelType}
            onChange={(e) => setForm({ ...form, kennelType: e.target.value })}
          >
            <option value="SMALL">Chuồng SMALL (200.000/đêm)</option>
            <option value="LARGE">Chuồng LARGE (250.000/đêm)</option>
          </select>
          <input
            type="date"
            value={form.checkInDate}
            onChange={(e) => setForm({ ...form, checkInDate: e.target.value })}
            required
          />
          <input
            type="number"
            min="1"
            max="30"
            value={form.nights}
            onChange={(e) => setForm({ ...form, nights: e.target.value })}
            required
          />
          <button type="submit">Đặt lịch</button>
        </form>
      </div>

      <div className="card">
        <h3>Danh sách đơn lưu trú</h3>
        <div className="filter-row">
          <input
            placeholder="Tìm theo tên thú cưng..."
            value={petNameFilter}
            onChange={(e) => setPetNameFilter(e.target.value)}
          />
          <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            <option value="BOOKED">BOOKED</option>
            <option value="CANCELLED">CANCELLED</option>
            <option value="COMPLETED">COMPLETED</option>
          </select>
          <button type="button" className="secondary" onClick={loadStays}>
            Lọc
          </button>
        </div>

        <table>
          <thead>
            <tr>
              <th>ID</th>
              <th>Thú cưng</th>
              <th>Chủ nuôi</th>
              <th>Chuồng</th>
              <th>Ngày nhận</th>
              <th>Số đêm</th>
              <th>Tổng tiền</th>
              <th>Phí đổi</th>
              <th>Số lần đổi</th>
              <th>Giảm giá</th>
              <th>Thực thu</th>
              <th>Trạng thái</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {stays.length === 0 ? (
              <tr>
                <td colSpan="13">Không có đơn nào khớp bộ lọc.</td>
              </tr>
            ) : (
              stays.map((stay) => (
                <StayRow
                  key={stay.id}
                  stay={stay}
                  historyOpen={openHistoryId === stay.id}
                  historyLogs={history[stay.id]}
                  onCancel={handleCancel}
                  onReschedule={openReschedule}
                  onComplete={openComplete}
                  onToggleHistory={toggleHistory}
                />
              ))
            )}
          </tbody>
        </table>
      </div>

      <div className="card">
        <h3>Báo cáo công suất và doanh thu theo ngày</h3>
        <div className="filter-row">
          <input type="date" value={reportDate} onChange={(e) => setReportDate(e.target.value)} />
          <button type="button" onClick={loadReport}>
            Xem báo cáo
          </button>
        </div>
        {report && <ReportView report={report} />}
      </div>

      {rescheduleModal && (
        <div className="modal-backdrop">
          <div className="modal">
            <h3>Đổi ngày nhận chuồng — Đơn #{rescheduleModal.id} ({rescheduleModal.petName})</h3>
            <p>
              Ngày hiện tại: {rescheduleModal.checkInDate} — Chuồng {rescheduleModal.kennelType}
            </p>
            <form onSubmit={submitReschedule}>
              <label>
                Ngày nhận chuồng mới (YYYY-MM-DD):
                <input
                  type="date"
                  value={rescheduleDate}
                  onChange={(e) => setRescheduleDate(e.target.value)}
                  required
                />
              </label>
              <div className="modal-actions">
                <button type="submit">Xác nhận đổi lịch</button>
                <button type="button" className="secondary" onClick={() => setRescheduleModal(null)}>
                  Đóng
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {completeModal && (
        <div className="modal-backdrop">
          <div className="modal">
            <h3>Hoàn tất đơn — Đơn #{completeModal.id} ({completeModal.petName})</h3>
            <p>
              Tổng tiền: {completeModal.totalPrice.toLocaleString("vi-VN")} VND — Phí đổi:{" "}
              {completeModal.totalFee.toLocaleString("vi-VN")} VND
            </p>
            <form onSubmit={submitComplete}>
              <label>
                Mã ưu đãi (tuỳ chọn, vd: PAW10):
                <input
                  placeholder="Để trống nếu không có"
                  value={loyaltyCode}
                  onChange={(e) => setLoyaltyCode(e.target.value)}
                />
              </label>
              <div className="modal-actions">
                <button type="submit">Xác nhận hoàn tất</button>
                <button type="button" className="secondary" onClick={() => setCompleteModal(null)}>
                  Đóng
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}

function StayRow({
  stay,
  historyOpen,
  historyLogs,
  onCancel,
  onReschedule,
  onComplete,
  onToggleHistory,
}) {
  const isBooked = stay.status === "BOOKED";
  return (
    <>
      <tr>
        <td>{stay.id}</td>
        <td>{stay.petName}</td>
        <td>{stay.ownerName}</td>
        <td>{stay.kennelType}</td>
        <td>{stay.checkInDate}</td>
        <td>{stay.nights}</td>
        <td>{stay.totalPrice.toLocaleString("vi-VN")}</td>
        <td>{stay.totalFee.toLocaleString("vi-VN")}</td>
        <td>{stay.rescheduleCount}</td>
        <td>{stay.discount.toLocaleString("vi-VN")}</td>
        <td>{stay.finalAmount != null ? stay.finalAmount.toLocaleString("vi-VN") : "-"}</td>
        <td>{stay.status}</td>
        <td>
          {isBooked && (
            <>
              <button type="button" className="secondary" onClick={() => onReschedule(stay)}>
                Đổi lịch
              </button>{" "}
              <button type="button" className="secondary" onClick={() => onComplete(stay)}>
                Hoàn tất
              </button>{" "}
              <button type="button" className="secondary" onClick={() => onCancel(stay)}>
                Huỷ
              </button>
            </>
          )}
          {" "}
          <button type="button" className="secondary" onClick={() => onToggleHistory(stay.id)}>
            {historyOpen ? "Ẩn LS" : "Lịch sử"}
          </button>
        </td>
      </tr>
      {historyOpen && (
        <tr>
          <td colSpan="13">
            <div className="history-box">
              <strong>Lịch sử đổi lịch đơn #{stay.id}:</strong>
              {!historyLogs ? (
                <div>Đang tải...</div>
              ) : historyLogs.length === 0 ? (
                <div>Chưa có lần đổi lịch nào.</div>
              ) : (
                <table>
                  <thead>
                    <tr>
                      <th>Ngày cũ</th>
                      <th>Ngày mới</th>
                      <th>Số ngày báo trước</th>
                      <th>Phí (VND)</th>
                      <th>Thời điểm thực hiện</th>
                    </tr>
                  </thead>
                  <tbody>
                    {historyLogs.map((log) => (
                      <tr key={log.id}>
                        <td>{log.oldCheckInDate}</td>
                        <td>{log.newCheckInDate}</td>
                        <td>{log.daysBefore}</td>
                        <td>{log.fee.toLocaleString("vi-VN")}</td>
                        <td>{log.performedAt}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </div>
          </td>
        </tr>
      )}
    </>
  );
}

function ReportView({ report }) {
  const fmt = (n) => n.toLocaleString("vi-VN");
  return (
    <div>
      <h4>Báo cáo ngày {report.date}</h4>
      <table>
        <thead>
          <tr>
            <th>Loại chuồng</th>
            <th>Sức chứa</th>
            <th>Đã dùng</th>
            <th>Còn trống</th>
          </tr>
        </thead>
        <tbody>
          {report.capacity.map((c) => (
            <tr key={c.kennelType}>
              <td>{c.kennelType}</td>
              <td>{c.capacity}</td>
              <td>{c.used}</td>
              <td>{c.remaining}</td>
            </tr>
          ))}
        </tbody>
      </table>
      <table style={{ marginTop: 12 }}>
        <tbody>
          <tr>
            <td>Số đơn hoàn tất</td>
            <td>{report.completedCount}</td>
          </tr>
          <tr>
            <td>Doanh thu gốc (Σ totalPrice)</td>
            <td>{fmt(report.totalRevenue)} VND</td>
          </tr>
          <tr>
            <td>Tổng phí đổi lịch (Σ totalFee)</td>
            <td>{fmt(report.totalRescheduleFee)} VND</td>
          </tr>
          <tr>
            <td>Tổng giảm giá (Σ discount)</td>
            <td>{fmt(report.totalDiscount)} VND</td>
          </tr>
          <tr>
            <td><strong>Doanh thu thực thu (Σ finalAmount)</strong></td>
            <td><strong>{fmt(report.totalFinalAmount)} VND</strong></td>
          </tr>
        </tbody>
      </table>
    </div>
  );
}
