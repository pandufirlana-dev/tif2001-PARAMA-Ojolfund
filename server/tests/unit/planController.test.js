jest.mock('../../src/config/db', () => ({ query: jest.fn() }));
jest.mock('@sentry/node', () => ({ captureException: jest.fn() }));

const pool = require('../../src/config/db');
const { addSaving, putPlan, getPlan, bills } = require('../../src/controllers/planController');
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
