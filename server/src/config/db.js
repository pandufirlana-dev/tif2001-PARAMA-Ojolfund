require('dotenv').config();
const { Pool } = require('pg');
const Sentry = require('../instrument');

// Ambil angka positif dari env; jika kosong/tidak valid pakai nilai bawaan.
const toPositiveInt = (value, fallback) => {
  const n = Number.parseInt(value, 10);
  return Number.isFinite(n) && n > 0 ? n : fallback;
};

// Konfigurasi pool untuk free-tier cloud (Render + Neon/Supabase):
// - max kecil: free-tier database membatasi jumlah koneksi bersamaan.
// - idleTimeoutMillis < batas idle server DB agar koneksi mati dibuang lebih dulu.
// - connectionTimeoutMillis: gagal cepat (bukan menggantung) bila DB sedang cold start.
// - keepAlive: mencegah koneksi idle dipotong oleh load balancer.
const pool = new Pool({
  connectionString: process.env.DATABASE_URL,
  ssl: { rejectUnauthorized: false },
  max: toPositiveInt(process.env.PG_POOL_MAX, 10),
  idleTimeoutMillis: toPositiveInt(process.env.PG_IDLE_TIMEOUT_MS, 30000),
  connectionTimeoutMillis: toPositiveInt(process.env.PG_CONNECT_TIMEOUT_MS, 10000),
  keepAlive: true,
});

// WAJIB: tanpa handler ini, error pada koneksi idle (mis. DB memutus koneksi)
// menjadi "unhandled 'error' event" dan mematikan seluruh proses Node.
pool.on('error', (err) => {
  console.error('PG pool idle client error:', err.message);
  Sentry.captureException(err);
});

// Snapshot kondisi pool untuk bukti verifikasi stabilitas koneksi.
pool.stats = () => ({
  total: pool.totalCount,
  idle: pool.idleCount,
  waiting: pool.waitingCount,
  max: pool.options.max,
});

module.exports = pool;
