// Harus di-require paling awal (sebelum express) agar auto-instrumentation Sentry aktif.
require('dotenv').config();
const Sentry = require('@sentry/node');

const dsn = process.env.SENTRY_DSN;

if (dsn) {
  Sentry.init({
    dsn,
    environment: process.env.NODE_ENV || 'development',
    tracesSampleRate: 0.1,
  });
  console.info('Sentry aktif');
} else {
  console.warn('SENTRY_DSN tidak diset, Sentry dinonaktifkan');
}

module.exports = Sentry;
