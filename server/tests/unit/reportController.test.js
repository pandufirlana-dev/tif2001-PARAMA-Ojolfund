jest.mock('../../src/config/db', () => ({ query: jest.fn() }));
jest.mock('@sentry/node', () => ({ captureException: jest.fn() }));

const pool = require('../../src/config/db');
const {
  getReport,
  resolveRange,
  buildBars,
  fuelStats,
} = require('../../src/controllers/reportController');
const { createRes } = require('../helpers/mockRes');

describe('resolveRange', () => {
  test('weekly: Senin-Minggu pekan yang memuat tanggal (Minggu 27 Des 2026 → 21-27 Des)', () => {
    const r = resolveRange({ period: 'weekly', date: '2026-12-27' });
    expect([r.from, r.to, r.prevFrom, r.prevTo]).toEqual([
      '2026-12-21',
      '2026-12-27',
      '2026-12-14',
      '2026-12-20',
    ]);
  });
  test('monthly: bulan kalender dan bulan sebelumnya (lintas tahun)', () => {
    const r = resolveRange({ period: 'monthly', date: '2026-01-15' });
    expect([r.from, r.to, r.prevFrom, r.prevTo]).toEqual([
      '2026-01-01',
      '2026-01-31',
      '2025-12-01',
      '2025-12-31',
    ]);
  });
  test.each([
    [{ period: 'yearly' }],
    [{ period: 'custom' }],
    [{ period: 'custom', date_from: '2026-01-01', date_to: '2028-01-01' }],
    [{ period: 'weekly', date: 'besok' }],
  ])('menolak %j', (q) => expect(resolveRange(q).error).toBeDefined());
});

test('buildBars: weekly = 7 batang harian terisi nol; monthly = per pekan', () => {
  const weekly = resolveRange({ period: 'weekly', date: '2026-12-23' });
  const bars = buildBars(weekly, new Map([['2026-12-22', { gross: 100, profit: 70 }]]));
  expect(bars).toHaveLength(7);
  expect(bars[1]).toEqual({ label: '2026-12-22', gross: 100, net: 70 });
  const monthly = resolveRange({ period: 'monthly', date: '2026-12-10' });
  expect(
    buildBars(monthly, new Map([['2026-12-22', { gross: 100, profit: 70 }]])).find(
      (b) => b.label === '2026-12-21',
    ).gross,
  ).toBe(100);
});

test('fuelStats: liter pengisian terakhir tidak dihitung; <2 data → null', () => {
  expect(
    fuelStats([{ odometer_km: 100, amount: 20000, price_per_liter: 10000 }]).km_per_l,
  ).toBeNull();
  const s = fuelStats([
    { odometer_km: 1100, amount: 20000, price_per_liter: 10000 },
    { odometer_km: 1000, amount: 20000, price_per_liter: 10000 },
  ]);
  expect(s).toEqual({ distance_km: 100, liters: 2, km_per_l: 50 });
});

test('getReport merangkum laba, delta, jam kerja, hari terbaik', async () => {
  pool.query
    .mockResolvedValueOnce({
      rows: [
        { day: '2026-12-22', gross: '100000', commission: '20000', expense: '10000' },
        { day: '2026-12-23', gross: '50000', commission: '10000', expense: '0' },
      ],
    })
    .mockResolvedValueOnce({ rows: [{ profit: '60000' }] })
    .mockResolvedValueOnce({ rows: [{ seconds: '7200' }] })
    .mockResolvedValueOnce({ rows: [] });
  const res = createRes();
  await getReport({ user: { id: 'u' }, query: { period: 'weekly', date: '2026-12-23' } }, res);
  const d = res.json.mock.calls[0][0].data;
  expect(d).toMatchObject({
    income_gross: 150000,
    commission_total: 30000,
    income_net: 120000,
    expense_total: 10000,
    profit: 110000,
    delta_amount: 50000,
    delta_percent: 83,
    work_seconds: 7200,
    profit_per_hour: 55000,
    km_per_l: null,
    best_day: { date: '2026-12-22', profit: 70000 },
  });
});

test('getReport: periode salah → 400 tanpa query', async () => {
  pool.query.mockReset();
  const res = createRes();
  await getReport({ user: { id: 'u' }, query: { period: 'x' } }, res);
  expect(res.status).toHaveBeenCalledWith(400);
  expect(pool.query).not.toHaveBeenCalled();
});

test('getReport: pekan hanya berisi pengeluaran → best_day null (bukan hari rugi)', async () => {
  pool.query.mockReset();
  pool.query
    .mockResolvedValueOnce({
      rows: [{ day: '2026-12-22', gross: '0', commission: '0', expense: '25000' }],
    })
    .mockResolvedValueOnce({ rows: [{ profit: '0' }] })
    .mockResolvedValueOnce({ rows: [{ seconds: '0' }] })
    .mockResolvedValueOnce({ rows: [] });
  const res = createRes();
  await getReport({ user: { id: 'u' }, query: { period: 'weekly', date: '2026-12-23' } }, res);
  const d = res.json.mock.calls[0][0].data;
  expect(d.profit).toBe(-25000);
  expect(d.best_day).toBeNull();
});
