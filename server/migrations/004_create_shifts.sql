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
