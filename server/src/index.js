const Sentry = require('./instrument');
const express = require('express');
const cors = require('cors');
const pool = require('./config/db');
const authRoutes = require('./routes/authRoutes');

const app = express();
app.use(cors());
app.use(express.json());

app.get('/api/v1/health', async (req, res) => {
  try {
    const started = Date.now();
    await pool.query('SELECT 1');
    res.json({
      status: 'ok',
      database: 'connected',
      dbLatencyMs: Date.now() - started,
      pool: pool.stats(),
      uptimeSec: Math.round(process.uptime()),
    });
  } catch (err) {
    console.error('DB error:', err.message);
    res.status(500).json({ status: 'error', database: 'disconnected', pool: pool.stats() });
  }
});

app.use('/api/v1/auth', authRoutes);

// Endpoint uji Sentry: hanya aktif di luar production, atau jika ENABLE_SENTRY_TEST=true.
if (process.env.NODE_ENV !== 'production' || process.env.ENABLE_SENTRY_TEST === 'true') {
  app.get('/api/v1/debug-sentry', () => {
    throw new Error('OjolFund debug: uji pemantauan Sentry server');
  });
}

Sentry.setupExpressErrorHandler(app);

app.use((err, req, res, _next) => {
  console.error('Unhandled error:', err.message);
  res.status(500).json({ message: 'Terjadi kesalahan pada server' });
});

const PORT = process.env.PORT || 5000;
const server = app.listen(PORT, () => console.info(`Server running on port ${PORT}`));

// Render mengirim SIGTERM saat deploy ulang: berhenti menerima request baru,
// tutup pool agar koneksi DB tidak menggantung, lalu keluar.
const shutdown = (signal) => {
  console.info(`${signal} diterima, menutup server dan pool database...`);
  server.close(async () => {
    await pool.end().catch((err) => console.error('Gagal menutup pool:', err.message));
    process.exit(0);
  });
  setTimeout(() => process.exit(1), 10000).unref();
};
process.on('SIGTERM', () => shutdown('SIGTERM'));
process.on('SIGINT', () => shutdown('SIGINT'));
