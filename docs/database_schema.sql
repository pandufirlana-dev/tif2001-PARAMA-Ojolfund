CREATE TABLE IF NOT EXISTS users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name VARCHAR(100) NOT NULL,
  email VARCHAR(150) UNIQUE NOT NULL,
  password VARCHAR(255) NOT NULL,
  role VARCHAR(20) DEFAULT 'user',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Sprint 2: transaksi driver (pemasukan dan pengeluaran).
-- Skrip yang sama ada di server/migrations/002_create_transactions.sql.
CREATE TABLE IF NOT EXISTS transactions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  type VARCHAR(10) NOT NULL CHECK (type IN ('income', 'expense')),
  category VARCHAR(30) NOT NULL,
  platform VARCHAR(20) CHECK (platform IN ('gojek', 'grab', 'maxim', 'lainnya')),
  amount INTEGER NOT NULL CHECK (amount > 0),
  commission_percent NUMERIC(5, 2) NOT NULL DEFAULT 0
    CHECK (commission_percent >= 0 AND commission_percent <= 100),
  payment_method VARCHAR(10) NOT NULL DEFAULT 'tunai'
    CHECK (payment_method IN ('tunai', 'dompet', 'qris', 'debit')),
  title VARCHAR(150),
  notes TEXT,
  receipt_url TEXT,
  occurred_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT transactions_category_matches_type CHECK (
    (type = 'income' AND category IN ('order', 'tip', 'bonus')) OR
    (type = 'expense' AND category IN ('bbm', 'parkir', 'makan', 'paket_data', 'servis', 'lainnya'))
  ),
  CONSTRAINT transactions_platform_only_income CHECK (
    type = 'income' OR (platform IS NULL AND commission_percent = 0)
  )
);

CREATE INDEX IF NOT EXISTS idx_transactions_user_occurred ON transactions (user_id, occurred_at DESC);
CREATE INDEX IF NOT EXISTS idx_transactions_user_type ON transactions (user_id, type);

-- ===== Modul lanjutan (migrasi 003-005 dari server/migrations) =====

-- 003: kendaraan, pengingat servis, dan catatan BBM driver.
-- Jalankan di Supabase SQL Editor setelah 002. Aman diulang (IF NOT EXISTS).

CREATE TABLE IF NOT EXISTS vehicles (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  name VARCHAR(100) NOT NULL,
  plate VARCHAR(20),
  odometer_km INTEGER NOT NULL DEFAULT 0 CHECK (odometer_km >= 0),
  standard_km_per_l NUMERIC(5, 2) CHECK (standard_km_per_l > 0),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_vehicles_user ON vehicles (user_id);

CREATE TABLE IF NOT EXISTS vehicle_service_reminders (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  vehicle_id UUID NOT NULL REFERENCES vehicles(id) ON DELETE CASCADE,
  name VARCHAR(100) NOT NULL,
  interval_km INTEGER CHECK (interval_km > 0),
  last_service_km INTEGER CHECK (last_service_km >= 0),
  due_date DATE,
  notes VARCHAR(500),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_service_reminders_user_vehicle
  ON vehicle_service_reminders (user_id, vehicle_id);

-- Catatan isi BBM. Tautan ke transactions bersifat opsional (aplikasi yang membuat transaksinya).
CREATE TABLE IF NOT EXISTS fuel_logs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  vehicle_id UUID REFERENCES vehicles(id) ON DELETE SET NULL,
  transaction_id UUID REFERENCES transactions(id) ON DELETE SET NULL,
  fuel_type VARCHAR(20) NOT NULL CHECK (fuel_type IN ('pertalite', 'pertamax', 'shell_super', 'lainnya')),
  price_per_liter INTEGER NOT NULL CHECK (price_per_liter > 0),
  amount INTEGER NOT NULL CHECK (amount > 0),
  odometer_km INTEGER CHECK (odometer_km >= 0),
  station VARCHAR(100),
  payment_method VARCHAR(10) NOT NULL DEFAULT 'tunai'
    CHECK (payment_method IN ('tunai', 'dompet', 'qris', 'debit')),
  notes VARCHAR(500),
  filled_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_fuel_logs_user_filled ON fuel_logs (user_id, filled_at DESC);

-- 004: shift kerja driver + tautan opsional transactions.shift_id.
-- Jalankan di Supabase SQL Editor setelah 003. Aman diulang.

CREATE TABLE IF NOT EXISTS shifts (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  vehicle_id UUID REFERENCES vehicles(id) ON DELETE SET NULL,
  started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  ended_at TIMESTAMPTZ,
  paused_at TIMESTAMPTZ,
  paused_total_seconds INTEGER NOT NULL DEFAULT 0 CHECK (paused_total_seconds >= 0),
  notes VARCHAR(500),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT shifts_end_after_start CHECK (ended_at IS NULL OR ended_at >= started_at)
);
CREATE INDEX IF NOT EXISTS idx_shifts_user_started ON shifts (user_id, started_at DESC);
-- Satu driver hanya boleh punya satu shift yang sedang berjalan.
CREATE UNIQUE INDEX IF NOT EXISTS uniq_shifts_one_active ON shifts (user_id) WHERE ended_at IS NULL;

ALTER TABLE transactions
  ADD COLUMN IF NOT EXISTS shift_id UUID REFERENCES shifts(id) ON DELETE SET NULL;
CREATE INDEX IF NOT EXISTS idx_transactions_shift ON transactions (shift_id);

-- 005: rencana keuangan driver (target, amplop, tagihan/cicilan, dana darurat).
-- Jalankan di Supabase SQL Editor setelah 004. Aman diulang.

-- Satu baris per user.
CREATE TABLE IF NOT EXISTS plans (
  user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  monthly_target INTEGER NOT NULL DEFAULT 0 CHECK (monthly_target >= 0),
  emergency_target INTEGER NOT NULL DEFAULT 0 CHECK (emergency_target >= 0),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS envelopes (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  title VARCHAR(100) NOT NULL,
  amount INTEGER NOT NULL CHECK (amount >= 0),
  spent INTEGER NOT NULL DEFAULT 0 CHECK (spent >= 0),
  notes VARCHAR(500),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_envelopes_user ON envelopes (user_id);

-- kind: 'leasing' (cicilan kendaraan) atau 'bill' (tagihan lain).
CREATE TABLE IF NOT EXISTS bills (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  kind VARCHAR(10) NOT NULL DEFAULT 'bill' CHECK (kind IN ('leasing', 'bill')),
  name VARCHAR(100) NOT NULL,
  amount INTEGER NOT NULL CHECK (amount > 0),
  due_date DATE,
  paid BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_bills_user_due ON bills (user_id, due_date);

-- Buku besar dana darurat: setoran positif, penarikan negatif. Saldo = SUM(amount).
CREATE TABLE IF NOT EXISTS savings_entries (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  amount INTEGER NOT NULL CHECK (amount <> 0),
  notes VARCHAR(500),
  occurred_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_savings_user_occurred ON savings_entries (user_id, occurred_at DESC);

-- ===== Migrasi 006: profil user dan kolom tambahan (server/migrations/006) =====

-- 006: kolom profil user dan kolom tambahan modul lapangan. Hanya penambahan kolom.
-- Jalankan di Supabase SQL Editor setelah 005. Aman diulang (IF NOT EXISTS).

ALTER TABLE users
  ADD COLUMN IF NOT EXISTS phone VARCHAR(20),
  ADD COLUMN IF NOT EXISTS area_narik VARCHAR(100),
  ADD COLUMN IF NOT EXISTS avatar_url TEXT;

ALTER TABLE vehicles
  ADD COLUMN IF NOT EXISTS manufacture_year SMALLINT CHECK (manufacture_year BETWEEN 1980 AND 2100),
  ADD COLUMN IF NOT EXISTS main_fuel VARCHAR(20)
    CHECK (main_fuel IN ('pertalite', 'pertamax', 'shell_super', 'lainnya')),
  ADD COLUMN IF NOT EXISTS tank_capacity_l NUMERIC(5, 2) CHECK (tank_capacity_l > 0),
  ADD COLUMN IF NOT EXISTS is_primary BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE vehicle_service_reminders
  ADD COLUMN IF NOT EXISTS component VARCHAR(100),
  ADD COLUMN IF NOT EXISTS estimated_cost INTEGER CHECK (estimated_cost >= 0);

ALTER TABLE shifts
  ADD COLUMN IF NOT EXISTS start_odometer_km INTEGER CHECK (start_odometer_km >= 0),
  ADD COLUMN IF NOT EXISTS active_platforms TEXT[],
  ADD COLUMN IF NOT EXISTS start_capital INTEGER NOT NULL DEFAULT 0 CHECK (start_capital >= 0);

ALTER TABLE envelopes
  ADD COLUMN IF NOT EXISTS icon VARCHAR(30),
  ADD COLUMN IF NOT EXISTS opening_balance INTEGER NOT NULL DEFAULT 0 CHECK (opening_balance >= 0),
  ADD COLUMN IF NOT EXISTS auto_save BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE bills
  ADD COLUMN IF NOT EXISTS remaining_tenor SMALLINT CHECK (remaining_tenor >= 0),
  ADD COLUMN IF NOT EXISTS remind_days_before SMALLINT NOT NULL DEFAULT 3
    CHECK (remind_days_before BETWEEN 0 AND 30);

ALTER TABLE plans
  ADD COLUMN IF NOT EXISTS daily_target INTEGER NOT NULL DEFAULT 0 CHECK (daily_target >= 0),
  ADD COLUMN IF NOT EXISTS emergency_percent SMALLINT NOT NULL DEFAULT 0
    CHECK (emergency_percent BETWEEN 0 AND 100);

-- ===== Migrasi 008: odometer akhir shift (server/migrations/008_shift_end_odometer.sql) =====
ALTER TABLE shifts ADD COLUMN IF NOT EXISTS end_odometer_km INTEGER CHECK (end_odometer_km >= 0);

DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'shifts_odometer_order') THEN
    ALTER TABLE shifts ADD CONSTRAINT shifts_odometer_order
      CHECK (end_odometer_km IS NULL OR start_odometer_km IS NULL OR end_odometer_km >= start_odometer_km);
  END IF;
END $$;
