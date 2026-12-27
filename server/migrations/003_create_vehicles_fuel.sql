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
