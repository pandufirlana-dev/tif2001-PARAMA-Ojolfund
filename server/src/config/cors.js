// Origin diambil dari CORS_ORIGINS (pisahkan koma).
const parseOrigins = (raw = '') =>
  raw.split(',').map((o) => o.trim()).filter(Boolean);

const buildCorsOptions = (env = process.env) => {
  const origins = parseOrigins(env.CORS_ORIGINS);
  if (origins.length === 0) {
    // Produksi: tanpa daftar origin = semua klien web DITOLAK (fail-closed).
    // Aplikasi Android tidak terpengaruh karena tidak memakai CORS.
    return env.NODE_ENV === 'production' ? { origin: false } : {};
  }
  return {
    origin: origins,
    methods: ['GET', 'POST', 'PUT', 'DELETE'],
    allowedHeaders: ['Content-Type', 'Authorization'],
    maxAge: 600,
  };
};

module.exports = { parseOrigins, buildCorsOptions };