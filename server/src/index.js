const Sentry = require('./instrument');
const express = require('express');
const cors = require('cors');
const pool = require('./config/db');
const authRoutes = require('./routes/authRoutes');
const transactionRoutes = require('./routes/transactionRoutes');

const app = express();
// CORS_ORIGINS=https://a.vercel.app,https://b.com (pisahkan koma). Kosong = semua origin diizinkan.
// Aplikasi Android tidak terkena CORS, jadi ini hanya berdampak pada klien web.
const allowedOrigins = (process.env.CORS_ORIGINS || '')
  .split(',')
  .map((origin) => origin.trim())
  .filter(Boolean);
app.use(cors(allowedOrigins.length > 0 ? { origin: allowedOrigins } : undefined));
app.use(express.json({ limit: '100kb' }));

app.get('/api/v1/health', async (req, res) => {
  try {
    await pool.query('SELECT 1');
    res.json({
      status: 'ok',
      database: 'connected',
      pool: { total: pool.totalCount, idle: pool.idleCount, waiting: pool.waitingCount },
    });
  } catch (err) {
    console.error('DB error:', err.message);
    res.status(500).json({ status: 'error', database: 'disconnected' });
  }
});

app.use('/api/v1/auth', authRoutes);
app.use('/api/v1/transactions', transactionRoutes);

// Endpoint uji Sentry: hanya aktif di luar production, atau jika ENABLE_SENTRY_TEST=true.
if (process.env.NODE_ENV !== 'production' || process.env.ENABLE_SENTRY_TEST === 'true') {
  app.get('/api/v1/debug-sentry', () => {
    throw new Error('OjolFund debug: uji pemantauan Sentry server');
  });
}

Sentry.setupExpressErrorHandler(app);

app.use((err, req, res, _next) => {
  if (err.type === 'entity.parse.failed') {
    return res.status(400).json({ message: 'Body JSON tidak valid' });
  }
  if (err.type === 'entity.too.large') {
    return res.status(413).json({ message: 'Body terlalu besar' });
  }
  console.error('Unhandled error:', err.message);
  return res.status(500).json({ message: 'Terjadi kesalahan pada server' });
});

const PORT = process.env.PORT || 5000;
app.listen(PORT, () => console.info(`Server running on port ${PORT}`));
