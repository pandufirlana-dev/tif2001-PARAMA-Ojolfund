const pool = require('../config/db');
const serverError = require('../utils/serverError');
const { makeCrud, isUuid, notFound, checkField } = require('../utils/resource');

// Durasi kerja bersih (detik) = (akhir - mulai) - total jeda. Akhir = selesai, atau saat jeda, atau sekarang.
const durationSeconds = (row) => {
  const end = row.ended_at || row.paused_at || new Date();
  const total = Math.floor((new Date(end) - new Date(row.started_at)) / 1000);
  return Math.max(0, total - row.paused_total_seconds);
};

const has = (v) => v !== null && v !== undefined;
const ODOMETER_MSG = 'Odometer akhir tidak boleh lebih kecil dari odometer awal';
const PLATFORMS = ['gojek', 'grab', 'maxim', 'lainnya'];

// Total transaksi per shift ikut pada GET (daftar dan detail) lewat JOIN LATERAL.
const TOTALS_FROM = `shifts LEFT JOIN LATERAL (
  SELECT COALESCE(SUM(amount) FILTER (WHERE type = 'income'), 0)::bigint AS income_gross,
         COALESCE(SUM(ROUND(amount * commission_percent / 100.0))
           FILTER (WHERE type = 'income'), 0)::bigint AS commission_total,
         COALESCE(SUM(amount) FILTER (WHERE type = 'expense'), 0)::bigint AS expense_total,
         (COUNT(*) FILTER (WHERE type = 'income'))::int AS order_count
  FROM transactions WHERE shift_id = shifts.id) tx ON TRUE`;

// Hanya ada pada GET; respons POST/PUT/pause/finish tidak membawanya.
const totals = (row) => {
  if (row.income_gross === undefined) return {};
  const gross = Number(row.income_gross);
  const commission = Number(row.commission_total);
  const expense = Number(row.expense_total);
  return {
    income_gross: gross,
    commission_total: commission,
    income_net: gross - commission,
    expense_total: expense,
    profit: gross - commission - expense,
    order_count: row.order_count,
  };
};

const shifts = makeCrud({
  table: 'shifts',
  from: TOTALS_FROM,
  select: 'shifts.*, tx.income_gross, tx.commission_total, tx.expense_total, tx.order_count',
  order: 'started_at DESC',
  filters: ['vehicle_id'],
  range: 'started_at',
  conflict: 'Masih ada shift yang sedang berjalan, selesaikan dulu',
  fields: [
    { name: 'vehicle_id', type: 'ref', table: 'vehicles' },
    { name: 'started_at', type: 'ts', now: true },
    { name: 'ended_at', type: 'ts' },
    { name: 'paused_at', type: 'ts' },
    { name: 'paused_total_seconds', type: 'int', def: 0, max: 604800 },
    { name: 'start_odometer_km', type: 'int', max: 10000000 },
    { name: 'end_odometer_km', type: 'int', max: 10000000 },
    { name: 'active_platforms', type: 'list', values: PLATFORMS },
    { name: 'start_capital', type: 'int', def: 0 },
    { name: 'notes', type: 'text', max: 500 },
  ],
  cross: (v) => {
    if (v.ended_at && v.started_at && v.ended_at < v.started_at) {
      return 'ended_at tidak boleh sebelum started_at';
    }
    const both = has(v.end_odometer_km) && has(v.start_odometer_km);
    return both && v.end_odometer_km < v.start_odometer_km ? ODOMETER_MSG : null;
  },
  extra: (row) => ({
    is_active: !row.ended_at,
    duration_seconds: durationSeconds(row),
    distance_km:
      has(row.end_odometer_km) && has(row.start_odometer_km)
        ? row.end_odometer_km - row.start_odometer_km
        : null,
    ...totals(row),
  }),
});

// GET /shifts/active → shift yang sedang berjalan, atau { data: null }.
const getActive = async (req, res) => {
  try {
    const result = await pool.query(
      'SELECT * FROM shifts WHERE user_id = $1 AND ended_at IS NULL',
      [req.user.id],
    );
    return res.status(200).json({ data: result.rows[0] ? shifts.toJson(result.rows[0]) : null });
  } catch (err) {
    return serverError(res, err);
  }
};

// Jeda/lanjut/selesai dihitung di server agar jam server yang jadi acuan, bukan jam HP.
const PAUSED_SECONDS = 'EXTRACT(EPOCH FROM (NOW() - paused_at))::int';
const ACTIONS = {
  pause: ['paused_at = NOW()', 'AND paused_at IS NULL'],
  resume: [
    `paused_total_seconds = paused_total_seconds + ${PAUSED_SECONDS}, paused_at = NULL`,
    'AND paused_at IS NOT NULL',
  ],
  finish: [
    `paused_total_seconds = paused_total_seconds + COALESCE(${PAUSED_SECONDS}, 0), paused_at = NULL, ended_at = NOW(), end_odometer_km = COALESCE($3::int, end_odometer_km)`,
    '',
  ],
};

const act = (name) => async (req, res) => {
  if (!isUuid(req.params.id)) return res.status(400).json({ message: 'ID tidak valid' });
  const [set, guard] = ACTIONS[name];
  const params = [req.params.id, req.user.id];
  if (name === 'finish') {
    // Body opsional { end_odometer_km }; tanpa body shift tetap bisa diselesaikan.
    const km = req.body && req.body.end_odometer_km;
    const checked = checkField({ name: 'end_odometer_km', type: 'int', max: 10000000 }, km);
    if (checked.error) return res.status(400).json({ message: checked.error });
    params.push(checked.value);
  }
  try {
    const result = await pool.query(
      `UPDATE shifts SET ${set}, updated_at = NOW()
       WHERE id = $1 AND user_id = $2 AND ended_at IS NULL ${guard} RETURNING *`,
      params,
    );
    if (result.rows.length > 0) {
      return res
        .status(200)
        .json({ message: 'Shift diperbarui', data: shifts.toJson(result.rows[0]) });
    }
    const exists = await pool.query('SELECT 1 FROM shifts WHERE id = $1 AND user_id = $2', [
      req.params.id,
      req.user.id,
    ]);
    if (exists.rows.length === 0) return notFound(res);
    return res.status(409).json({ message: 'Status shift tidak sesuai untuk aksi ini' });
  } catch (err) {
    if (err.code === '23514') return res.status(400).json({ message: ODOMETER_MSG });
    return serverError(res, err);
  }
};

module.exports = {
  shifts,
  getActive,
  pause: act('pause'),
  resume: act('resume'),
  finish: act('finish'),
  durationSeconds,
};
