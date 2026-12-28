const pool = require('../config/db');
const serverError = require('../utils/serverError');
const { parseDateRange } = require('../utils/query');

const DAY_MS = 86400000;
const WIB_DATE = "(occurred_at AT TIME ZONE 'Asia/Jakarta')::date";
// Laba per baris: pemasukan bersih (setelah komisi) atau minus pengeluaran.
const PROFIT_SQL = `CASE WHEN type = 'income'
  THEN amount - ROUND(amount * commission_percent / 100.0) ELSE -amount END`;
const MAX_CUSTOM_DAYS = 366;

const toMs = (date) => Date.parse(`${date}T00:00:00Z`);
const fmt = (ms) => new Date(ms).toISOString().slice(0, 10);
const addDays = (date, n) => fmt(toMs(date) + n * DAY_MS);
const daysBetween = (from, to) => Math.round((toMs(to) - toMs(from)) / DAY_MS) + 1;
const mondayOf = (date) => addDays(date, -((new Date(`${date}T00:00:00Z`).getUTCDay() + 6) % 7));
// Server di UTC, hari driver mengikuti WIB (UTC+7).
const todayWib = () => fmt(Date.now() + 7 * 3600000);

// weekly = Senin-Minggu pekan yang memuat ?date; monthly = bulan kalender yang memuat ?date;
// custom = date_from..date_to. Mengembalikan { from, to, prevFrom, prevTo } atau { error }.
const resolveRange = (query) => {
  const period = query.period || 'weekly';
  if (!['weekly', 'monthly', 'custom'].includes(period)) {
    return { error: 'Period harus salah satu dari: weekly, monthly, custom' };
  }
  if (period === 'custom') {
    const range = parseDateRange(query);
    if (range.error) return { error: range.error };
    if (!range.dateFrom || !range.dateTo)
      return { error: 'Period custom wajib date_from dan date_to' };
    const length = daysBetween(range.dateFrom, range.dateTo);
    if (length > MAX_CUSTOM_DAYS)
      return { error: `Rentang custom maksimal ${MAX_CUSTOM_DAYS} hari` };
    return {
      period,
      from: range.dateFrom,
      to: range.dateTo,
      prevFrom: addDays(range.dateFrom, -length),
      prevTo: addDays(range.dateFrom, -1),
    };
  }
  const anchor = parseDateRange({ date_from: query.date });
  if (anchor.error) return { error: 'date harus berformat YYYY-MM-DD yang valid' };
  const day = anchor.dateFrom || todayWib();
  if (period === 'weekly') {
    const from = mondayOf(day);
    return {
      period,
      from,
      to: addDays(from, 6),
      prevFrom: addDays(from, -7),
      prevTo: addDays(from, -1),
    };
  }
  const [y, m] = day.split('-').map(Number);
  const from = fmt(Date.UTC(y, m - 1, 1));
  const prevFrom = fmt(Date.UTC(y, m - 2, 1));
  return { period, from, to: fmt(Date.UTC(y, m, 0)), prevFrom, prevTo: addDays(from, -1) };
};

// Satu batang per hari; monthly dan custom > 31 hari dikelompokkan per pekan (label = Senin).
const buildBars = (range, dayMap) => {
  const length = daysBetween(range.from, range.to);
  const weekly = range.period === 'monthly' || (range.period === 'custom' && length > 31);
  const bars = new Map();
  for (let i = 0; i < length; i += 1) {
    const date = addDays(range.from, i);
    const label = weekly ? mondayOf(date) : date;
    const bar = bars.get(label) || { label, gross: 0, net: 0 };
    const row = dayMap.get(date);
    if (row) {
      bar.gross += row.gross;
      bar.net += row.profit;
    }
    bars.set(label, bar);
  }
  return [...bars.values()];
};

// Efisiensi metode tangki-penuh: bensin yang diisi pada pengisian ke-k habis sampai pengisian ke-(k+1),
// jadi liter pengisian TERAKHIR tidak dihitung. shortcut: isi sebagian menyimpang; upgrade bila ada flag "penuh".
const fuelStats = (rows) => {
  if (rows.length < 2) return { distance_km: null, liters: null, km_per_l: null };
  const sorted = [...rows].sort((a, b) => a.odometer_km - b.odometer_km);
  const distance = sorted[sorted.length - 1].odometer_km - sorted[0].odometer_km;
  const liters = sorted.slice(0, -1).reduce((sum, r) => sum + r.amount / r.price_per_liter, 0);
  return {
    distance_km: distance,
    liters: Math.round(liters * 100) / 100,
    km_per_l: liters > 0 ? Math.round((distance / liters) * 10) / 10 : null,
  };
};

// GET /reports?period=weekly|monthly|custom&date=&date_from=&date_to=
const getReport = async (req, res) => {
  const range = resolveRange(req.query);
  if (range.error) return res.status(400).json({ message: range.error });
  const uid = req.user.id;

  try {
    const daily = await pool.query(
      `SELECT to_char(${WIB_DATE}, 'YYYY-MM-DD') AS day,
              COALESCE(SUM(amount) FILTER (WHERE type = 'income'), 0)::bigint AS gross,
              COALESCE(SUM(ROUND(amount * commission_percent / 100.0))
                FILTER (WHERE type = 'income'), 0)::bigint AS commission,
              COALESCE(SUM(amount) FILTER (WHERE type = 'expense'), 0)::bigint AS expense
       FROM transactions
       WHERE user_id = $1 AND ${WIB_DATE} BETWEEN $2::date AND $3::date
       GROUP BY 1`,
      [uid, range.from, range.to],
    );
    const previous = await pool.query(
      `SELECT COALESCE(SUM(${PROFIT_SQL}), 0)::bigint AS profit FROM transactions
       WHERE user_id = $1 AND ${WIB_DATE} BETWEEN $2::date AND $3::date`,
      [uid, range.prevFrom, range.prevTo],
    );
    const work = await pool.query(
      `SELECT COALESCE(SUM(GREATEST(0, EXTRACT(EPOCH FROM
                (COALESCE(ended_at, paused_at, NOW()) - started_at)) - paused_total_seconds)), 0)::bigint AS seconds
       FROM shifts
       WHERE user_id = $1 AND (started_at AT TIME ZONE 'Asia/Jakarta')::date BETWEEN $2::date AND $3::date`,
      [uid, range.from, range.to],
    );
    const fuel = await pool.query(
      `SELECT odometer_km, amount, price_per_liter FROM fuel_logs
       WHERE user_id = $1 AND odometer_km IS NOT NULL
         AND (filled_at AT TIME ZONE 'Asia/Jakarta')::date BETWEEN $2::date AND $3::date`,
      [uid, range.from, range.to],
    );

    const dayMap = new Map();
    let gross = 0;
    let commission = 0;
    let expense = 0;
    for (const r of daily.rows) {
      const row = {
        gross: Number(r.gross),
        profit: Number(r.gross) - Number(r.commission) - Number(r.expense),
      };
      dayMap.set(r.day, row);
      gross += Number(r.gross);
      commission += Number(r.commission);
      expense += Number(r.expense);
    }
    const profit = gross - commission - expense;
    const prevProfit = Number(previous.rows[0].profit);
    const workSeconds = Number(work.rows[0].seconds);
    // Hari terbaik hanya bermakna bila labanya positif (pekan tanpa pemasukan tidak punya hari terbaik).
    const top = [...dayMap.entries()].sort((a, b) => b[1].profit - a[1].profit)[0];
    const best = top && top[1].profit > 0 ? top : null;

    return res.status(200).json({
      data: {
        period: range.period,
        date_from: range.from,
        date_to: range.to,
        income_gross: gross,
        commission_total: commission,
        income_net: gross - commission,
        expense_total: expense,
        profit,
        previous: { date_from: range.prevFrom, date_to: range.prevTo, profit: prevProfit },
        delta_amount: profit - prevProfit,
        delta_percent:
          prevProfit === 0
            ? null
            : Math.round(((profit - prevProfit) / Math.abs(prevProfit)) * 100),
        work_seconds: workSeconds,
        profit_per_hour: workSeconds > 0 ? Math.round(profit / (workSeconds / 3600)) : null,
        ...fuelStats(fuel.rows),
        best_day: best ? { date: best[0], profit: best[1].profit } : null,
        bars: buildBars(range, dayMap),
      },
    });
  } catch (err) {
    return serverError(res, err);
  }
};

module.exports = { getReport, resolveRange, buildBars, fuelStats };
