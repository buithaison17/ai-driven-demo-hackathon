CREATE DATABASE IF NOT EXISTS pawcare_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE pawcare_db;

DROP TABLE IF EXISTS reschedule_logs;
DROP TABLE IF EXISTS stays;

CREATE TABLE stays (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  pet_name VARCHAR(100) NOT NULL,
  owner_name VARCHAR(100) NOT NULL,
  kennel_type VARCHAR(10) NOT NULL,
  check_in_date DATE NOT NULL,
  nights INT NOT NULL,
  total_price INT NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'BOOKED',
  reschedule_count INT NOT NULL DEFAULT 0,
  total_fee INT NOT NULL DEFAULT 0,
  discount INT NOT NULL DEFAULT 0,
  final_amount INT NULL
);

CREATE TABLE reschedule_logs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  stay_id BIGINT NOT NULL,
  old_check_in_date DATE NOT NULL,
  new_check_in_date DATE NOT NULL,
  days_before INT NOT NULL,
  fee INT NOT NULL,
  performed_at DATETIME NOT NULL,
  INDEX idx_reschedule_logs_stay_id (stay_id)
);

-- Default system date (PAWCARE_TODAY): 2026-12-20
INSERT INTO stays (pet_name, owner_name, kennel_type, check_in_date, nights, total_price, status, reschedule_count, total_fee, discount, final_amount) VALUES
  ('Milo',  'Nguyen Minh Anh', 'SMALL', '2026-12-25', 2, 400000, 'BOOKED',    0, 0,      0,      NULL),
  ('Bong',  'Tran Quoc Bao',   'SMALL', '2026-12-22', 3, 600000, 'BOOKED',    0, 0,      0,      NULL),
  ('Lucky', 'Le Thu Ha',       'LARGE', '2026-12-20', 2, 500000, 'BOOKED',    0, 0,      0,      NULL),
  ('Kiki',  'Pham Gia Huy',    'SMALL', '2026-12-28', 1, 200000, 'CANCELLED', 0, 0,      0,      NULL),
  ('Max',   'Do Hai Nam',      'LARGE', '2026-12-15', 2, 500000, 'COMPLETED', 0, 0,      0,      500000),
  ('Su',    'Vo Lan Chi',      'SMALL', '2026-12-26', 1, 200000, 'BOOKED',    0, 0,      0,      NULL),
  ('Bi',    'Hoang Duc Anh',   'SMALL', '2026-12-26', 1, 200000, 'BOOKED',    0, 0,      0,      NULL),
  ('Na',    'Bui Thanh Mai',   'SMALL', '2026-12-26', 1, 200000, 'BOOKED',    0, 0,      0,      NULL),
  ('Xoai',  'Dang Quang Vinh', 'SMALL', '2026-12-26', 1, 200000, 'BOOKED',    0, 0,      0,      NULL);
