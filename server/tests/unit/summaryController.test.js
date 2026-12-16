jest.mock('../../src/config/db', () => ({ query: jest.fn() }));
jest.mock('@sentry/node', () => ({ captureException: jest.fn() }));

const pool = require('../../src/config/db');
const { getSummary } = require('../../src/controllers/summaryController');
const { createRes } = require('../helpers/mockRes');

const USER_ID = 'user-1';
const makeReq = (query = {}) => ({ user: { id: USER_ID }, query });

const totalsRow = {
  income_gross: '200000',
  commission_total: '40000',
  expense_total: '30000',
  income_count: 4,
  expense_count: 2,
};

const mockQueries = ({ totals = totalsRow, categories = [], platforms = [] } = {}) => {
  pool.query
    .mockResolvedValueOnce({ rows: [totals] })
    .mockResolvedValueOnce({ rows: categories })
    .mockResolvedValueOnce({ rows: platforms });
};

beforeEach(() => {
  pool.query.mockReset();
  jest.spyOn(console, 'error').mockImplementation(() => {});
});

afterEach(() => {
  jest.restoreAllMocks();
});

describe('getSummary (agregasi dasbor)', () => {
  test('angka bigint (string) diubah ke number, laba dan bersih dihitung', async () => {
    mockQueries();
    const res = createRes();
    await getSummary(makeReq(), res);

    expect(res.status).toHaveBeenCalledWith(200);
    const { data } = res.json.mock.calls[0][0];
    expect(data.income_gross).toBe(200000);
    expect(data.commission_total).toBe(40000);
    expect(data.income_net).toBe(160000);
    expect(data.expense_total).toBe(30000);
    expect(data.profit).toBe(130000);
    expect(data.income_count).toBe(4);
    expect(data.expense_count).toBe(2);
  });

  test('tanpa parameter tanggal → hari ini WIB (parameter null)', async () => {
    mockQueries();
    const res = createRes();
    await getSummary(makeReq(), res);
    expect(pool.query.mock.calls[0][1]).toEqual([USER_ID, null, null]);
    expect(pool.query.mock.calls[0][0]).toContain('Asia/Jakarta');
    expect(res.json.mock.calls[0][0].data.period).toEqual({ date_from: null, date_to: null });
  });

  test('rentang tanggal diteruskan sebagai parameter', async () => {
    mockQueries();
    const res = createRes();
    await getSummary(makeReq({ date_from: '2026-12-01', date_to: '2026-12-09' }), res);
    expect(pool.query.mock.calls[0][1]).toEqual([USER_ID, '2026-12-01', '2026-12-09']);
  });

  test('biaya BBM dan parkir diambil dari rincian kategori pengeluaran', async () => {
    mockQueries({
      categories: [
        { type: 'income', category: 'order', count: 4, total: '200000' },
        { type: 'expense', category: 'bbm', count: 1, total: '25000' },
        { type: 'expense', category: 'parkir', count: 1, total: '5000' },
      ],
    });
    const res = createRes();
    await getSummary(makeReq(), res);
    const { data } = res.json.mock.calls[0][0];
    expect(data.fuel_cost).toBe(25000);
    expect(data.parking_cost).toBe(5000);
    expect(data.by_category).toHaveLength(3);
    expect(data.by_category[1].total).toBe(25000);
  });

  test('porsi platform dihitung dari pendapatan bersih dan diberi nama tampilan', async () => {
    mockQueries({
      platforms: [
        { platform: 'gojek', trips: 3, gross: '95000', net: '72000' },
        { platform: 'grab', trips: 2, gross: '51000', net: '38000' },
        { platform: 'maxim', trips: 1, gross: '19000', net: '15000' },
      ],
    });
    const res = createRes();
    await getSummary(makeReq(), res);
    const { by_platform: platforms } = res.json.mock.calls[0][0].data;
    expect(platforms[0].name).toBe('GoRide');
    expect(platforms[0].net).toBe(72000);
    expect(platforms[0].share_percent).toBe(57.6);
    expect(platforms[1].share_percent).toBe(30.4);
    expect(platforms[2].share_percent).toBe(12);
  });

  test('tidak ada data → semua angka 0 dan daftar kosong', async () => {
    mockQueries({
      totals: { income_gross: '0', commission_total: '0', expense_total: '0', income_count: 0, expense_count: 0 },
    });
    const res = createRes();
    await getSummary(makeReq(), res);
    const { data } = res.json.mock.calls[0][0];
    expect(data.profit).toBe(0);
    expect(data.by_platform).toEqual([]);
    expect(data.by_category).toEqual([]);
  });

  test('rentang tanggal tidak valid → 400 tanpa query', async () => {
    const res = createRes();
    await getSummary(makeReq({ date_from: 'besok' }), res);
    expect(res.status).toHaveBeenCalledWith(400);
    expect(pool.query).not.toHaveBeenCalled();
  });

  test('error database → 500', async () => {
    pool.query.mockRejectedValue(new Error('db down'));
    const res = createRes();
    await getSummary(makeReq(), res);
    expect(res.status).toHaveBeenCalledWith(500);
  });
});
