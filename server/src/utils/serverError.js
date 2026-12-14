const Sentry = require('@sentry/node');

// Membalas 500 sekaligus mengirim galat ke Sentry (jika DSN aktif).
const serverError = (res, err, message = 'Terjadi kesalahan pada server') => {
  console.error(err);
  Sentry.captureException(err);
  return res.status(500).json({ message });
};

module.exports = serverError;
