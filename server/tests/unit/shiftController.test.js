jest.mock('../../src/config/db', () => ({ query: jest.fn() }));
jest.mock('@sentry/node', () => ({ captureException: jest.fn() }));

const pool = require('../../src/config/db');
const { shifts, finish, pause, durationSeconds } = require('../../src/controllers/shiftController');
const { createTransaction } = require('../../src/controllers/transactionController');
const { createRes } = require('../helpers/mockRes');

const UID = '11111111-1111-4111-8111-111111111111';
const SID = '44444444-4444-4444-8444-444444444444';
const req = (over = {}) => ({ user: { id: UID }, params: {}, query: {}, body: {}, ...over });

beforeEach(() => {
  pool.query.mockReset();
  jest.spyOn(console, 'error').mockImplementation(() => {});
});
afterEach(() => jest.restoreAllMocks());

describe('durationSeconds', () => {
  test('selesai: dikurangi total jeda; sedang jeda: berhenti di paused_at', () => {
    const base = { started_at: '2026-12-01T00:00:00Z', paused_total_seconds: 600 };
    expect(durationSeconds({ ...base, ended_at: '2026-12-01T01:00:00Z' })).toBe(3000);
    expect(durationSeconds({ ...base, ended_at: null, paused_at: '2026-12-01T00:30:00Z' })).toBe(
      1200,
    );
    expect(durationSeconds({ ...base, ended_at: '2026-12-01T00:05:00Z' })).toBe(0);
  });
});

describe('shifts', () => {
  test('mulai shift kedua saat masih aktif → 409', async () => {
    pool.query.mockRejectedValueOnce(Object.assign(new Error('dup'), { code: '23505' }));
    const res = createRes();
    await shifts.create(req(), res);
    expect(res.status).toHaveBeenCalledWith(409);
  });

  test('ended_at sebelum started_at → 400', async () => {
    const res = createRes();
    await shifts.create(
      req({ body: { started_at: '2026-12-02T00:00:00Z', ended_at: '2026-12-01T00:00:00Z' } }),
      res,
    );
    expect(res.status).toHaveBeenCalledWith(400);
  });

  test('finish: 200 bila aktif; 404 bila bukan milik user; 409 bila sudah selesai', async () => {
    const row = {
      id: SID,
      started_at: '2026-12-01T00:00:00Z',
      ended_at: '2026-12-01T02:00:00Z',
      paused_total_seconds: 0,
      paused_at: null,
    };
    pool.query.mockResolvedValueOnce({ rows: [row] });
    const ok = createRes();
    await finish(req({ params: { id: SID } }), ok);
    expect(ok.status).toHaveBeenCalledWith(200);
    expect(ok.json.mock.calls[0][0].data.duration_seconds).toBe(7200);

    pool.query.mockResolvedValueOnce({ rows: [] }).mockResolvedValueOnce({ rows: [] });
    const missing = createRes();
    await finish(req({ params: { id: SID } }), missing);
    expect(missing.status).toHaveBeenCalledWith(404);

    pool.query.mockResolvedValueOnce({ rows: [] }).mockResolvedValueOnce({ rows: [{}] });
    const done = createRes();
    await pause(req({ params: { id: SID } }), done);
    expect(done.status).toHaveBeenCalledWith(409);
  });
});

describe('transaksi dengan shift_id', () => {
  const body = { type: 'income', amount: 10000, shift_id: SID };
  test('shift milik orang lain ditolak 400 sebelum INSERT', async () => {
    pool.query.mockResolvedValueOnce({ rows: [] });
    const res = createRes();
    await createTransaction(req({ body }), res);
    expect(res.status).toHaveBeenCalledWith(400);
    expect(pool.query).toHaveBeenCalledTimes(1);
  });
  test('shift milik sendiri → INSERT membawa shift_id', async () => {
    pool.query.mockResolvedValueOnce({ rows: [{}] }).mockResolvedValueOnce({
      rows: [{ id: 't', type: 'income', amount: 10000, commission_percent: '0', shift_id: SID }],
    });
    const res = createRes();
    await createTransaction(req({ body }), res);
    expect(res.status).toHaveBeenCalledWith(201);
    expect(pool.query.mock.calls[1][1]).toContain(SID);
  });
});

describe('total transaksi per shift', () => {
  test('GET menyertakan pendapatan dan laba; respons POST tidak', async () => {
    const base = {
      id: SID,
      started_at: '2026-12-01T00:00:00Z',
      ended_at: '2026-12-01T02:00:00Z',
      paused_total_seconds: 0,
    };
    pool.query.mockResolvedValueOnce({
      rows: [
        {
          ...base,
          income_gross: '100000',
          commission_total: '20000',
          expense_total: '15000',
          order_count: 4,
        },
      ],
    });
    const res = createRes();
    await shifts.get(req({ params: { id: SID } }), res);
    expect(res.json.mock.calls[0][0].data).toMatchObject({
      income_gross: 100000,
      income_net: 80000,
      expense_total: 15000,
      profit: 65000,
      order_count: 4,
    });

    pool.query.mockResolvedValueOnce({ rows: [base] });
    const created = createRes();
    await shifts.create(req(), created);
    expect(created.json.mock.calls[0][0].data.profit).toBeUndefined();
  });
});

describe('odometer akhir shift', () => {
  const doneRow = {
    id: SID,
    started_at: '2026-12-01T00:00:00Z',
    ended_at: '2026-12-01T02:00:00Z',
    paused_total_seconds: 0,
    paused_at: null,
    start_odometer_km: 1000,
    end_odometer_km: 1042,
  };

  test('finish membawa end_odometer_km sebagai $3 dan menghitung distance_km', async () => {
    pool.query.mockResolvedValueOnce({ rows: [doneRow] });
    const res = createRes();
    await finish(req({ params: { id: SID }, body: { end_odometer_km: 1042 } }), res);
    expect(pool.query.mock.calls[0][1]).toEqual([SID, UID, 1042]);
    expect(res.json.mock.calls[0][0].data).toMatchObject({
      end_odometer_km: 1042,
      distance_km: 42,
    });
  });

  test('finish tanpa body tetap jalan ($3 null); nilai tidak valid → 400 tanpa query', async () => {
    pool.query.mockResolvedValueOnce({ rows: [{ ...doneRow, end_odometer_km: null }] });
    const ok = createRes();
    await finish(req({ params: { id: SID } }), ok);
    expect(pool.query.mock.calls[0][1]).toEqual([SID, UID, null]);
    expect(ok.json.mock.calls[0][0].data.distance_km).toBeNull();

    pool.query.mockClear();
    const bad = createRes();
    await finish(req({ params: { id: SID }, body: { end_odometer_km: -5 } }), bad);
    expect(bad.status).toHaveBeenCalledWith(400);
    expect(pool.query).not.toHaveBeenCalled();
  });

  test('odometer akhir < awal: ditolak database (23514) → 400; PUT juga ditolak sebelum query', async () => {
    pool.query.mockRejectedValueOnce(Object.assign(new Error('check'), { code: '23514' }));
    const res = createRes();
    await finish(req({ params: { id: SID }, body: { end_odometer_km: 10 } }), res);
    expect(res.status).toHaveBeenCalledWith(400);
    expect(res.json).toHaveBeenCalledWith({
      message: 'Odometer akhir tidak boleh lebih kecil dari odometer awal',
    });

    pool.query.mockClear();
    const put = createRes();
    await shifts.update(
      req({ params: { id: SID }, body: { start_odometer_km: 100, end_odometer_km: 50 } }),
      put,
    );
    expect(put.status).toHaveBeenCalledWith(400);
    expect(pool.query).not.toHaveBeenCalled();
  });
});
