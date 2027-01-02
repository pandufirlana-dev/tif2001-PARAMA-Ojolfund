const Sentry = require('./instrument');
const express = require('express');
const cors = require('cors');
const { buildCorsOptions } = require('./config/cors');
const helmet = require('helmet');
const { rateLimit } = require('express-rate-limit');
const pool = require('./config/db');
const authRoutes = require('./routes/authRoutes');
const transactionRoutes = require('./routes/transactionRoutes');
const adminRoutes = require('./routes/adminRoutes');
const resourceRoutes = require('./routes/resourceRoutes');

// Produksi tidak boleh jalan dengan rahasia JWT kosong/pendek (mis. nilai contoh .env.example).
if (process.env.NODE_ENV === 'production' && (process.env.JWT_SECRET || '').length < 32) {
  console.error('JWT_SECRET wajib diisi minimal 32 karakter di production');
  process.exit(1);
}

const app = express();
app.disable('x-powered-by');
app.set('trust proxy', 1); // wajib di Render, kalau tidak semua user dianggap satu IP
app.use(helmet());
// Konfigurasi CORS ada di config/cors.js (produksi tanpa CORS_ORIGINS = ditutup).
app.use(cors(buildCorsOptions()));
app.use(express.json({ limit: '100kb' }));

const authLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 30,
  standardHeaders: 'draft-7',
  legacyHeaders: false,
  message: { message: 'Terlalu banyak percobaan, coba lagi beberapa menit lagi' },
});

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

app.use('/api/v1/auth', authLimiter, authRoutes);
app.use('/api/v1/transactions', transactionRoutes);
app.use('/api/v1/admin', adminRoutes);
app.use('/api/v1', resourceRoutes);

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
