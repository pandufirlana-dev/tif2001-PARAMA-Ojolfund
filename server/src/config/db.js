require('dotenv').config();
const { Pool } = require('pg');

// shortcut: hanya mengenali localhost/127.0.0.1; host lain (mis. container Docker) tetap memakai SSL.
const isLocal = /@(localhost|127\.0\.0\.1)(:|\/|$)/.test(process.env.DATABASE_URL || '');

const pool = new Pool({
  connectionString: process.env.DATABASE_URL,
  // PostgreSQL lokal biasanya tanpa SSL; Supabase wajib SSL.
  ssl: isLocal ? false : { rejectUnauthorized: false },
  // Batas koneksi kecil: paket gratis Supabase dan Render punya jatah koneksi terbatas.
  max: Number(process.env.DB_POOL_MAX) || 5,
  idleTimeoutMillis: 30000,
  connectionTimeoutMillis: 10000,
  keepAlive: true,
});

// Koneksi idle yang diputus server (misal database dijeda) hanya dicatat dan tidak membuat
// proses crash. Pool otomatis membuat koneksi baru pada permintaan berikutnya.
pool.on('error', (err) => {
  console.error('Koneksi idle database error:', err.message);
});

module.exports = pool;
