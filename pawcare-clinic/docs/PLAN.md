# PLAN.md — Kế hoạch chia việc & điểm kiểm chứng

Mỗi phase kết thúc bằng một bước verify chạy thật; không sang phase sau khi verify fail.

## Phase 0 — Nền tảng (DONE)
- [x] Commit baseline starter kit.
- [x] `AGENTS.md`, `docs/REQUIREMENTS.md`, `docs/PLAN.md`.
- Verify: `git log` có commit gốc; `.env` không bị track (`git ls-files | grep env`).

## Phase 1 — Backend Vấn đề 1
- Entity `Stay`, `KennelType`, `StayStatus`; repository; `StayService.listStays/createStay/cancelStay`; `StayController`; `ApiException` + `GlobalExceptionHandler`; mở rộng `init.sql`.
- Verify (curl, backend đang chạy):
  1. `GET /api/stays?petName=%20milo%20` → chứa đơn Milo.
  2. `GET /api/stays?status=WRONG` → 400 `{"error":...}`.
  3. `POST /api/stays` hợp lệ → 201, totalPrice đúng.
  4. `POST /api/stays` `checkInDate=2026-02-31` → 400; `checkInDate=2026-12-19` → 400; `nights=31` → 400.
  5. Tạo đủ 4 đơn SMALL ngày 2026-12-27 → đơn thứ 5 → 409.
  6. `POST /api/stays/4/cancel` (Kiki đã CANCELLED) → 409; `/stays/99/cancel` → 404; huỷ đơn BOOKED → 200 và `SELECT` vẫn thấy dòng.

## Phase 2 — Backend Vấn đề 2
- Entity `RescheduleLog` + bảng `reschedule_logs`; `rescheduleStay`, `getHistory`.
- Verify:
  1. Đổi đơn #1 (Milo, 2026-12-25, cách TODAY 5 ngày) → fee=0, count=1.
  2. Đổi đơn #2 (Bong, 2026-12-22, 2 ngày) → fee=round(600000*15%)=90000.
  3. Đổi đơn #3 (Lucky, 2026-12-20, 0 ngày) → fee=round(500000*30%)=150000.
  4. Lần đổi thứ 3 liên tiếp → 409.
  5. `newCheckInDate` = ngày cũ / < TODAY / `2026-02-30` → 400.
  6. Lấp đầy 4 LARGE ngày đích → đổi vào ngày đó → 409 (tách riêng SMALL/LARGE).
  7. `GET /api/stays/{id}/history` → đúng số dòng, reload vẫn còn (SELECT DB).

## Phase 3 — Backend Vấn đề 3
- `completeStay`, `dailyReport`.
- Verify:
  1. Complete đơn #2 (Bong, 3 đêm) với `PAW10` → discount=min(60000,100000)=60000; finalAmount=600000+totalFee-60000.
  2. Complete đơn 1 đêm với `PAW10` → 400; mã `ABC` → 400.
  3. Complete đơn đã COMPLETED → 409; sau đó cancel/reschedule → 409.
  4. `GET /api/reports/daily?date=2026-12-26` → capacity SMALL used=4 remaining=0; revenue các chỉ số đúng.
  5. `?date=2026-2-3`, thiếu `date` → 400.

## Phase 4 — Frontend
- Viết lại `App.jsx`: fetch list+filter, form tạo đơn, nút Huỷ/Đổi lịch/Hoàn tất/Xem lịch sử, panel báo cáo ngày.
- Verify: `npm run build` pass; `npm run dev` + thao tác tay các luồng chính; reload trang dữ liệu còn (đọc từ MySQL).

## Phase 5 — Bàn giao
- `git diff --stat` rà soát phạm vi; `git status` sạch; `npm run build` log; điền `submission.md` bằng output chạy thật; commit docs.
