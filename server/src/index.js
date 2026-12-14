const Sentry = require('./instrument');
const express = require('express');
const cors = require('cors');
const pool = require('./config/db');
const authRoutes = require('./routes/authRoutes');
const transactionRoutes = require('./routes/transactionRoutes');

const app = express();
app.use(cors());
app.use(express.json());

app.get('/api/v1/health', async (req, res) => {
  try {
    await pool.query('SELECT 1');
    res.json({ status: 'ok', database: 'connected' });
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
  console.error('Unhandled error:', err.message);
  res.status(500).json({ message: 'Terjadi kesalahan pada server' });
});

const PORT = process.env.PORT || 5000;
app.listen(PORT, () => console.info(`Server running on port ${PORT}`));
