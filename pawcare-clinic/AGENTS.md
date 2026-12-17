# AGENTS.md — Quy ước dự án PawCare Clinic (dành cho coding agent)

Tài liệu này là **hợp đồng bắt buộc** giữa người và agent. Mọi thay đổi mã nguồn phải tuân thủ.

## 1. Quy ước chung

- Toàn bộ tên mới (class, biến, hàm, cột, endpoint, field JSON) đặt bằng **tiếng Anh có nghĩa**.
- Không đổi giá trị mặc định `PAWCARE_TODAY=2026-12-20` trong `application.properties` / `.env.example`.
- Không commit `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`.
- Mọi lỗi nghiệp vụ trả về HTTP status đúng + body JSON `{"error": "<mô tả>"}` qua `ApiException` + `GlobalExceptionHandler`. Không trả stack trace cho client.
- Backend chạy cổng 8080, frontend cổng 5173, proxy `/api` qua `vite.config.js`.

## 2. Hằng số nghiệp vụ (single source of truth: `StayService`)

| Quy tắc | Giá trị |
|---|---|
| Sức chứa mỗi loại chuồng / ngày | 4 đơn `BOOKED` (SMALL, LARGE tính riêng) |
| Giá/đêm | SMALL = 200.000, LARGE = 250.000 VND |
| Số đêm hợp lệ | integer 1..30 |
| Số lần đổi lịch tối đa | 2 (lần thứ 3 → 409) |
| Phí đổi lịch | >=3 ngày báo trước: 0; 1–2 ngày: 15% totalPrice; 0 ngày: 30%; <0 ngày: 409 |
| Mã ưu đãi | chỉ `"PAW10"`, cần >= 2 đêm, giảm 10% totalPrice, trần 100.000 VND |
| finalAmount | `totalPrice + totalFee - discount` |

## 3. API contract (đã chốt — không đổi tên/path)

| Method | Path | Mô tả | Thành công | Lỗi chính |
|---|---|---|---|---|
| GET | `/api/health` | health check | 200 `{ok,today}` | - |
| GET | `/api/stays?petName=&status=` | danh sách, sort id ASC | 200 `Stay[]` | status sai → 400 |
| POST | `/api/stays` | tạo đơn | 201 `Stay` | validate → 400; đầy chỗ → 409 |
| POST | `/api/stays/{id}/cancel` | huỷ đơn | 200 `Stay` | 404 / 409 |
| POST | `/api/stays/{id}/reschedule` | đổi ngày `{newCheckInDate}` | 200 `{stay, fee, history[]}` | 400 / 404 / 409 |
| GET | `/api/stays/{id}/history` | lịch sử đổi lịch | 200 `RescheduleLog[]` | 404 |
| POST | `/api/stays/{id}/complete` | hoàn tất `{loyaltyCode?}` | 200 `Stay` | 400 / 404 / 409 |
| GET | `/api/reports/daily?date=` | báo cáo ngày | 200 `DailyReportResponse` | thiếu/sai date → 400 |

Quy ước lọc `petName`: trim khoảng trắng, `LIKE` không phân biệt hoa/thường.
Ngày luôn parse strict `uuuu-MM-dd` + `ResolverStyle.STRICT` (reject `2026-02-31`).

## 4. Cấu trúc mã nguồn

```
backend/src/main/java/com/pawcare/
  model/        Stay, RescheduleLog, KennelType, StayStatus (enum)
  repository/   StayRepository, RescheduleLogRepository
  service/      StayService (toàn bộ business rule)
  controller/   StayController, HealthController
  dto/          request/response records
  exception/    ApiException, GlobalExceptionHandler
```

Quy tắc: business rule chỉ nằm trong `StayService`; controller chỉ map HTTP; không gọi repository từ controller.

## 5. Lệnh kiểm chứng (bắt buộc chạy sau mỗi thay đổi)

```powershell
# Backend
cd pawcare-clinic/backend
.\gradlew.bat bootRun            # http://localhost:8080

# Frontend
cd pawcare-clinic/frontend
npm install
npm run build                    # phải pass, không lỗi
npm run dev                      # http://localhost:5173
```

Smoke test tối thiểu sau khi sửa backend:

```powershell
curl http://localhost:8080/api/health
curl "http://localhost:8080/api/stays?petName=%20milo%20"
curl -X POST http://localhost:8080/api/stays -H "Content-Type: application/json" -d '{"petName":"Test","ownerName":"A","kennelType":"SMALL","checkInDate":"2026-12-27","nights":1}'
```

## 6. Điều cấm

- Không sửa `sample-agent.diff`.
- Không hardcode TODAY, giá chuồng, sức chứa, tỉ lệ phí ở nơi khác ngoài `StayService`/enum.
- Không xoá bản ghi `stays` khi huỷ — chỉ đổi `status`.
- Không dùng `ddl-auto=create` (phải giữ `update`) để không mất dữ liệu.
