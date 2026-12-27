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
