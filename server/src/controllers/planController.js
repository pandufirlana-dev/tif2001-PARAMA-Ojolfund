const pool = require('../config/db');
const serverError = require('../utils/serverError');
const { makeCrud, validateBody } = require('../utils/resource');

const envelopes = makeCrud({
  table: 'envelopes',
  order: 'created_at ASC',
  fields: [
    { name: 'title', type: 'text', required: true, max: 100 },
    { name: 'amount', type: 'int', required: true },
    { name: 'spent', type: 'int', def: 0 },
    { name: 'icon', type: 'text', max: 30 },
    { name: 'opening_balance', type: 'int', def: 0 },
    { name: 'auto_save', type: 'bool', def: false },
    { name: 'notes', type: 'text', max: 500 },
  ],
});

const DAY_MS = 86400000;

// Sisa hari ke jatuh tempo (negatif = lewat) dihitung terhadap tanggal WIB; remind_now true bila
// belum lunas dan sudah masuk jendela pengingat (remind_days_before, termasuk yang lewat tempo).
// Server tidak mengirim notifikasi: aplikasi menjadwalkan alarm lokal memakai nilai ini.
const billReminder = (row, now = Date.now()) => {
  if (!row.due_date) return { days_until_due: null, remind_now: false };
  const wib = new Date(now + 7 * 3600 * 1000);
  const today = Date.UTC(wib.getUTCFullYear(), wib.getUTCMonth(), wib.getUTCDate());
  const due = Date.UTC(row.due_date.getFullYear(), row.due_date.getMonth(), row.due_date.getDate());
  const days = Math.round((due - today) / DAY_MS);
  return { days_until_due: days, remind_now: !row.paid && days <= row.remind_days_before };
};

const bills = makeCrud({
  table: 'bills',
  extra: billReminder,
  order: 'paid ASC, due_date ASC NULLS LAST, created_at ASC',
  filters: ['kind', 'paid'],
  fields: [
    { name: 'kind', type: 'enum', values: ['leasing', 'bill'], def: 'bill' },
    { name: 'name', type: 'text', required: true, max: 100 },
    { name: 'amount', type: 'int', min: 1, required: true },
    { name: 'due_date', type: 'date' },
    { name: 'paid', type: 'bool', def: false },
    { name: 'remaining_tenor', type: 'int', max: 600 },
    { name: 'remind_days_before', type: 'int', def: 3, max: 30 },
  ],
});

const PLAN_FIELDS = [
  { name: 'monthly_target', type: 'int', def: 0 },
  { name: 'emergency_target', type: 'int', def: 0 },
  { name: 'daily_target', type: 'int', def: 0 },
  { name: 'emergency_percent', type: 'int', def: 0, max: 100 },
];

// GET /plan → target bulanan & dana darurat (nol bila belum pernah diisi).
const getPlan = async (req, res) => {
  try {
    const result = await pool.query('SELECT * FROM plans WHERE user_id = $1', [req.user.id]);
    const row = result.rows[0] || {
      monthly_target: 0,
      emergency_target: 0,
      daily_target: 0,
      emergency_percent: 0,
      updated_at: null,
    };
    return res.status(200).json({
      data: {
        monthly_target: row.monthly_target,
        emergency_target: row.emergency_target,
        daily_target: row.daily_target,
        emergency_percent: row.emergency_percent,
        updated_at: row.updated_at,
      },
    });
  } catch (err) {
    return serverError(res, err);
  }
};

// PUT /plan → simpan (upsert) kedua target.
const putPlan = async (req, res) => {
  const { error, value } = validateBody(PLAN_FIELDS, req.body);
  if (error) return res.status(400).json({ message: error });
  try {
    const result = await pool.query(
      `INSERT INTO plans (user_id, monthly_target, emergency_target, daily_target, emergency_percent)
       VALUES ($1, $2, $3, $4, $5)
       ON CONFLICT (user_id) DO UPDATE
         SET monthly_target = EXCLUDED.monthly_target,
             emergency_target = EXCLUDED.emergency_target,
             daily_target = EXCLUDED.daily_target,
             emergency_percent = EXCLUDED.emergency_percent, updated_at = NOW()
       RETURNING monthly_target, emergency_target, daily_target, emergency_percent, updated_at`,
      [
        req.user.id,
        value.monthly_target,
        value.emergency_target,
        value.daily_target,
        value.emergency_percent,
      ],
    );
    return res.status(200).json({ message: 'Rencana disimpan', data: result.rows[0] });
  } catch (err) {
    if (err.code === '23503') {
      return res.status(401).json({ message: 'Akun tidak ditemukan, silakan login ulang' });
    }
    return serverError(res, err);
  }
};

const SAVINGS_FIELDS = [
  { name: 'amount', type: 'int', min: -1000000000, required: true },
  { name: 'notes', type: 'text', max: 500 },
  { name: 'occurred_at', type: 'ts', now: true },
];

const BALANCE_SQL =
  'SELECT COALESCE(SUM(amount), 0)::bigint AS balance FROM savings_entries WHERE user_id = $1';

// GET /savings → saldo dana darurat + 50 mutasi terakhir.
const listSavings = async (req, res) => {
  try {
    const balance = await pool.query(BALANCE_SQL, [req.user.id]);
    const rows = await pool.query(
      `SELECT id, amount, notes, occurred_at FROM savings_entries
       WHERE user_id = $1 ORDER BY occurred_at DESC, created_at DESC LIMIT 50`,
      [req.user.id],
    );
    return res
      .status(200)
      .json({ data: { balance: Number(balance.rows[0].balance), entries: rows.rows } });
  } catch (err) {
    return serverError(res, err);
  }
};

// POST /savings { amount } → amount positif = setoran, negatif = penarikan (tidak boleh melebihi saldo).
// shortcut: cek saldo dan INSERT satu statement tapi tanpa kunci; dua penarikan bersamaan bisa lolos, upgrade ke advisory lock bila perlu.
const addSaving = async (req, res) => {
  const { error, value } = validateBody(SAVINGS_FIELDS, req.body);
  if (error) return res.status(400).json({ message: error });
  if (value.amount === 0) return res.status(400).json({ message: 'amount tidak boleh 0' });
  try {
    const result = await pool.query(
      `INSERT INTO savings_entries (user_id, amount, notes, occurred_at)
       SELECT $1::uuid, $2::int, $3::text, COALESCE($4::timestamptz, NOW())
       WHERE ($2::int >= 0) OR (SELECT COALESCE(SUM(amount), 0) FROM savings_entries WHERE user_id = $1) + $2::int >= 0
       RETURNING id, amount, notes, occurred_at`,
      [req.user.id, value.amount, value.notes, value.occurred_at],
    );
    if (result.rows.length === 0) {
      return res.status(400).json({ message: 'Saldo dana darurat tidak cukup' });
    }
    const balance = await pool.query(BALANCE_SQL, [req.user.id]);
    return res.status(201).json({
      message: 'Data berhasil ditambahkan',
      data: { ...result.rows[0], balance: Number(balance.rows[0].balance) },
    });
  } catch (err) {
    if (err.code === '23503') {
      return res.status(401).json({ message: 'Akun tidak ditemukan, silakan login ulang' });
    }
    return serverError(res, err);
  }
};

module.exports = { envelopes, bills, billReminder, getPlan, putPlan, listSavings, addSaving };
