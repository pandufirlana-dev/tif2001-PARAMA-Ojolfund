require('dotenv').config();
const { Pool } = require('pg');

const pool = new Pool({
  connectionString: process.env.DATABASE_URL,
  ssl: { rejectUnauthorized: false },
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
