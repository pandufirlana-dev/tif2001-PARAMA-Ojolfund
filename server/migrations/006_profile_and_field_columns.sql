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
