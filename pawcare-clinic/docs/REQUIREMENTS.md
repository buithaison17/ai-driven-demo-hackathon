# REQUIREMENTS.md — Đặc tả & trường hợp biên

Mốc hệ thống: `TODAY = 2026-12-20` (env `PAWCARE_TODAY`). Dữ liệu mẫu: 9 đơn trong `database/init.sql`.

## Vấn đề 1 — Quản lý đơn cốt lõi

### Xem & lọc danh sách
- Trả toàn bộ đơn, `ORDER BY id ASC`.
- `petName`: trim 2 đầu, tìm gần đúng (`contains`), không phân biệt hoa/thường → `" milo "` phải khớp `"Milo"`. Truyền rỗng/chỉ khoảng trắng = không lọc.
- `status`: chỉ chấp nhận `BOOKED | CANCELLED | COMPLETED` (không phân biệt hoa thường); giá trị khác → **400** `{"error": ...}`.

### Tạo đơn `POST /api/stays`
Input: `petName`, `ownerName`, `kennelType` (SMALL|LARGE), `checkInDate` (YYYY-MM-DD), `nights` (int 1..30).

| # | Trường hợp biên | Kết quả |
|---|---|---|
| 1 | petName/ownerName null, rỗng, chỉ space | 400 |
| 2 | kennelType khác SMALL/LARGE | 400 |
| 3 | checkInDate sai format (`20/12/2026`, `2026-2-3`) | 400 |
| 4 | checkInDate không tồn tại (`2026-02-31`) | 400 |
| 5 | checkInDate < TODAY (vd `2026-12-19`) | 400 |
| 6 | nights = 0, 31, -1, null, `2.5` | 400 |
| 7 | Đã đủ 4 đơn BOOKED cùng kennelType cùng ngày | 409 |
| 8 | Hợp lệ | 201, `totalPrice = pricePerNight * nights`, status BOOKED |

Sức chứa tính **theo ngày nhận chuồng**, tách riêng SMALL/LARGE. Đơn CANCELLED/COMPLETED không chiếm chỗ.

### Huỷ đơn `POST /api/stays/{id}/cancel`
- Không tồn tại → 404. Status ≠ BOOKED → 409. BOOKED → 200, status=CANCELLED, **không xoá dòng**.

## Vấn đề 2 — Đổi lịch & lịch sử

`POST /api/stays/{id}/reschedule` body `{"newCheckInDate": "YYYY-MM-DD"}`.

| # | Trường hợp biên | Kết quả |
|---|---|---|
| 1 | Stay không tồn tại | 404 |
| 2 | Status CANCELLED/COMPLETED | 409 |
| 3 | rescheduleCount >= 2 (lần đổi thứ 3) | 409 |
| 4 | newCheckInDate sai format / không tồn tại | 400 |
| 5 | newCheckInDate == checkInDate hiện tại | 400 |
| 6 | newCheckInDate < TODAY | 400 |
| 7 | Ngày mới đã đủ 4 BOOKED cùng loại chuồng | 409 |
| 8 | daysBefore = DAYS.between(TODAY, **ngày cũ**) < 0 | 409 |
| 9 | daysBefore >= 3 | fee = 0 |
| 10 | daysBefore = 1 hoặc 2 | fee = round(totalPrice * 15%) |
| 11 | daysBefore = 0 | fee = round(totalPrice * 30%) |

Thành công: `checkInDate` = ngày mới, `rescheduleCount` +1, `totalFee` cộng dồn; ghi 1 dòng `reschedule_logs` (stay_id, old/new date, days_before, fee, performed_at). Response: `{stay, fee, history[]}`; `GET /api/stays/{id}/history` trả danh sách.

## Vấn đề 3 — Hoàn tất & báo cáo

### Hoàn tất `POST /api/stays/{id}/complete` body `{"loyaltyCode": "..."}` (tuỳ chọn)
- Không tồn tại → 404; status ≠ BOOKED → 409.
- Không gửi loyaltyCode / chuỗi rỗng → discount = 0.
- `"PAW10"` + nights >= 2 → discount = min(round(totalPrice*10%), 100.000).
- Mã khác `"PAW10"` → 400. `"PAW10"` + nights < 2 → 400.
- `finalAmount = totalPrice + totalFee - discount`; status = COMPLETED; lưu `discount`, `finalAmount`.
- Sau COMPLETED: cancel/reschedule/complete đều → 409.

### Báo cáo `GET /api/reports/daily?date=YYYY-MM-DD`
- Thiếu `date` hoặc sai format/không tồn tại → 400.
- `capacity[]`: mỗi loại {kennelType, capacity:4, used: số BOOKED checkInDate=date, remaining}.
- Trên đơn COMPLETED có `checkInDate = date`: `completedCount`, `totalRevenue` (ΣtotalPrice), `totalRescheduleFee` (ΣtotalFee), `totalDiscount` (Σdiscount), `totalFinalAmount` (ΣfinalAmount).

## Ngoài phạm vi (không làm)

- Xác thực/phân quyền người dùng, thanh toán online, email/SMS.
- Đổi số đêm/loại chuồng của đơn đã tạo; gộp/tách đơn.
- Báo cáo theo khoảng ngày, export Excel/PDF.
- Cho phép đổi lịch đơn có `checkInDate` đã quá TODAY (bị chặn 409).
