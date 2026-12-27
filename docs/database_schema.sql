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
