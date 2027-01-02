jest.mock('../../src/config/db', () => ({ query: jest.fn() }));
jest.mock('@sentry/node', () => ({ captureException: jest.fn() }));

const pool = require('../../src/config/db');
const {
  addSaving,
  putPlan,
  getPlan,
  bills,
  billReminder,
} = require('../../src/controllers/planController');
const { createRes } = require('../helpers/mockRes');

const req = (over = {}) => ({ user: { id: 'u1' }, params: {}, query: {}, body: {}, ...over });

beforeEach(() => {
  pool.query.mockReset();
  jest.spyOn(console, 'error').mockImplementation(() => {});
});
afterEach(() => jest.restoreAllMocks());

describe('dana darurat', () => {
  test('penarikan melebihi saldo (INSERT 0 baris) → 400 "Saldo dana darurat tidak cukup"', async () => {
    pool.query.mockResolvedValueOnce({ rows: [] });
    const res = createRes();
    await addSaving(req({ body: { amount: -500000 } }), res);
    expect(res.status).toHaveBeenCalledWith(400);
    expect(res.json).toHaveBeenCalledWith({ message: 'Saldo dana darurat tidak cukup' });
  });

  test('setoran → 201 dengan saldo terbaru', async () => {
    pool.query
      .mockResolvedValueOnce({ rows: [{ id: 's', amount: 100000 }] })
      .mockResolvedValueOnce({ rows: [{ balance: '350000' }] });
    const res = createRes();
    await addSaving(req({ body: { amount: 100000 } }), res);
    expect(res.status).toHaveBeenCalledWith(201);
    expect(res.json.mock.calls[0][0].data.balance).toBe(350000);
  });

  test('amount 0 atau bukan bilangan bulat → 400', async () => {
    for (const amount of [0, 1.5, 'x']) {
      const res = createRes();
      await addSaving(req({ body: { amount } }), res);
      expect(res.status).toHaveBeenCalledWith(400);
    }
    expect(pool.query).not.toHaveBeenCalled();
  });
});

describe('plan & tagihan', () => {
  test('GET /plan tanpa baris → nol', async () => {
    pool.query.mockResolvedValueOnce({ rows: [] });
    const res = createRes();
    await getPlan(req(), res);
    expect(res.json.mock.calls[0][0].data).toMatchObject({
      monthly_target: 0,
      emergency_target: 0,
    });
  });

  test('PUT /plan menolak target negatif', async () => {
    const res = createRes();
    await putPlan(req({ body: { monthly_target: -1 } }), res);
    expect(res.status).toHaveBeenCalledWith(400);
  });

  test('filter paid=true diubah ke boolean; paid=ya → 400', async () => {
    pool.query.mockResolvedValue({ rows: [{ total: 0 }] });
    const ok = createRes();
    await bills.list(req({ query: { paid: 'true' } }), ok);
    expect(pool.query.mock.calls[0][1]).toContain(true);
    const bad = createRes();
    await bills.list(req({ query: { paid: 'ya' } }), bad);
    expect(bad.status).toHaveBeenCalledWith(400);
  });
});

describe('pengingat tagihan (H-3)', () => {
  // 2026-12-31 10:00 WIB = 03:00 UTC; tanggal jatuh tempo dari pg berupa Date tengah malam lokal.
  const NOW = Date.UTC(2026, 11, 31, 3, 0, 0);
  const bill = (y, m, d, over = {}) => ({
    due_date: new Date(y, m - 1, d),
    paid: false,
    remind_days_before: 3,
    ...over,
  });

  test('3 hari lagi → remind_now; 4 hari → belum; lewat tempo tetap diingatkan', () => {
    expect(billReminder(bill(2027, 1, 3), NOW)).toEqual({ days_until_due: 3, remind_now: true });
    expect(billReminder(bill(2027, 1, 4), NOW)).toEqual({ days_until_due: 4, remind_now: false });
    expect(billReminder(bill(2026, 12, 29), NOW)).toEqual({ days_until_due: -2, remind_now: true });
  });

  test('sudah lunas atau tanpa jatuh tempo → tidak diingatkan', () => {
    expect(billReminder(bill(2027, 1, 1, { paid: true }), NOW).remind_now).toBe(false);
    expect(billReminder({ due_date: null }, NOW)).toEqual({
      days_until_due: null,
      remind_now: false,
    });
  });

  test('tanggal WIB dipakai saat UTC masih hari sebelumnya (00:30 WIB = 17:30 UTC)', () => {
    const lateNight = Date.UTC(2026, 11, 30, 17, 30, 0); // 31 Des 00:30 WIB
    expect(billReminder(bill(2027, 1, 3), lateNight).days_until_due).toBe(3);
  });
});
