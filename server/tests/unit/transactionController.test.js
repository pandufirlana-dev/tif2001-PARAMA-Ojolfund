jest.mock('../../src/config/db', () => ({ query: jest.fn() }));
jest.mock('../../src/config/storage', () => ({
  saveReceipt: jest.fn(),
  removeReceiptByUrl: jest.fn(),
}));
jest.mock('@sentry/node', () => ({ captureException: jest.fn() }));

const pool = require('../../src/config/db');
const { saveReceipt, removeReceiptByUrl } = require('../../src/config/storage');
const controller = require('../../src/controllers/transactionController');
const { createRes } = require('../helpers/mockRes');

const USER_ID = 'user-1';
const TX_ID = '11111111-1111-4111-8111-111111111111';
const JPEG = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10, 0x4a, 0x46]);

const makeRow = (overrides = {}) => ({
  id: TX_ID,
  user_id: USER_ID,
  type: 'income',
  category: 'order',
  platform: 'gojek',
  amount: 22500,
  commission_percent: '20.00',
  payment_method: 'dompet',
  title: 'Tebet ke Senayan',
  notes: 'Termasuk tip',
  receipt_url: null,
  occurred_at: '2026-12-09T04:42:00.000Z',
  created_at: '2026-12-09T04:42:00.000Z',
  updated_at: '2026-12-09T04:42:00.000Z',
  ...overrides,
});

const expenseRow = (overrides = {}) =>
  makeRow({
    type: 'expense',
    category: 'bbm',
    platform: null,
    amount: 25000,
    commission_percent: '0.00',
    payment_method: 'tunai',
    title: 'Pertalite 2,5 L SPBU 34',
    notes: null,
    ...overrides,
  });

const makeReq = (overrides = {}) => ({
  user: { id: USER_ID },
  params: {},
  query: {},
  body: {},
  ...overrides,
});

beforeEach(() => {
  pool.query.mockReset();
  saveReceipt.mockReset();
  removeReceiptByUrl.mockReset();
  jest.spyOn(console, 'error').mockImplementation(() => {});
});

afterEach(() => {
  jest.restoreAllMocks();
});

describe('createTransaction', () => {
  const body = {
    type: 'income',
    platform: 'gojek',
    amount: 22500,
    commission_percent: 20,
    payment_method: 'dompet',
    title: 'Tebet ke Senayan',
    notes: 'Termasuk tip',
  };

  test('F01 field valid → 201, komisi dan bersih dihitung, user diambil dari token', async () => {
    pool.query.mockResolvedValue({ rows: [makeRow()] });
    const res = createRes();
    await controller.createTransaction(makeReq({ body }), res);

    expect(res.status).toHaveBeenCalledWith(201);
    const { data } = res.json.mock.calls[0][0];
    expect(data.commission_amount).toBe(4500);
    expect(data.net_amount).toBe(18000);
    expect(data.signed_amount).toBe(18000);
    expect(data.commission_percent).toBe(20);
    expect(pool.query.mock.calls[0][1]).toEqual([
      USER_ID, 'income', 'order', 'gojek', 22500, 20, 'dompet',
      'Tebet ke Senayan', 'Termasuk tip', null, null,
    ]);
  });

  test('pengeluaran → signed_amount negatif', async () => {
    pool.query.mockResolvedValue({ rows: [expenseRow()] });
    const res = createRes();
    await controller.createTransaction(
      makeReq({ body: { type: 'expense', category: 'bbm', amount: 25000 } }),
      res,
    );
    expect(res.status).toHaveBeenCalledWith(201);
    expect(res.json.mock.calls[0][0].data.signed_amount).toBe(-25000);
    expect(res.json.mock.calls[0][0].data.net_amount).toBe(25000);
  });

  test('F02 field wajib kosong atau tidak valid → 400 tanpa query database', async () => {
    const res = createRes();
    await controller.createTransaction(makeReq({ body: { type: 'income' } }), res);
    expect(res.status).toHaveBeenCalledWith(400);
    expect(pool.query).not.toHaveBeenCalled();
  });

  test('akun sudah dihapus (kode 23503) → 401', async () => {
    pool.query.mockRejectedValue({ code: '23503' });
    const res = createRes();
    await controller.createTransaction(makeReq({ body }), res);
    expect(res.status).toHaveBeenCalledWith(401);
  });

  test('error database lain → 500', async () => {
    pool.query.mockRejectedValue(new Error('db down'));
    const res = createRes();
    await controller.createTransaction(makeReq({ body }), res);
    expect(res.status).toHaveBeenCalledWith(500);
    expect(res.json).toHaveBeenCalledWith({ message: 'Terjadi kesalahan pada server' });
  });
});

describe('listTransactions', () => {
  test('F04 default: halaman 1, limit 10, metadata paginasi lengkap', async () => {
    pool.query
      .mockResolvedValueOnce({ rows: [{ total: 25 }] })
      .mockResolvedValueOnce({ rows: [makeRow()] });
    const res = createRes();
    await controller.listTransactions(makeReq(), res);

    expect(res.status).toHaveBeenCalledWith(200);
    const payload = res.json.mock.calls[0][0];
    expect(payload.data).toHaveLength(1);
    expect(payload.pagination).toEqual({ currentPage: 1, limit: 10, totalRows: 25, totalPages: 3 });
    expect(pool.query.mock.calls[1][1]).toEqual([USER_ID, 10, 0]);
  });

  test('F04 halaman 3 limit 5 → offset 10', async () => {
    pool.query
      .mockResolvedValueOnce({ rows: [{ total: 30 }] })
      .mockResolvedValueOnce({ rows: [] });
    const res = createRes();
    await controller.listTransactions(makeReq({ query: { page: '3', limit: '5' } }), res);
    expect(pool.query.mock.calls[1][1]).toEqual([USER_ID, 5, 10]);
    expect(pool.query.mock.calls[1][0]).toContain('LIMIT $2 OFFSET $3');
  });

  test('F05 search memakai ILIKE, mencakup nama platform di aplikasi, dan % di-escape', async () => {
    pool.query
      .mockResolvedValueOnce({ rows: [{ total: 0 }] })
      .mockResolvedValueOnce({ rows: [] });
    const res = createRes();
    await controller.listTransactions(makeReq({ query: { search: 'GoRide%' } }), res);

    const sql = pool.query.mock.calls[0][0];
    expect(sql).toContain('ILIKE');
    expect(sql).toContain("'GoRide'");
    expect(sql).toContain('title');
    expect(pool.query.mock.calls[0][1]).toEqual([USER_ID, '%GoRide\\%%']);
  });

  test('F06 filter category mencocokkan kategori ATAU platform', async () => {
    pool.query
      .mockResolvedValueOnce({ rows: [{ total: 0 }] })
      .mockResolvedValueOnce({ rows: [] });
    const res = createRes();
    await controller.listTransactions(makeReq({ query: { category: 'gojek' } }), res);

    expect(pool.query.mock.calls[0][0]).toContain('(category = $2 OR platform = $2)');
    expect(pool.query.mock.calls[0][1]).toEqual([USER_ID, 'gojek']);
  });

  test('filter type dan rentang tanggal masuk ke WHERE sebagai parameter', async () => {
    pool.query
      .mockResolvedValueOnce({ rows: [{ total: 0 }] })
      .mockResolvedValueOnce({ rows: [] });
    const res = createRes();
    await controller.listTransactions(
      makeReq({ query: { type: 'expense', date_from: '2026-12-01', date_to: '2026-12-09' } }),
      res,
    );
    const sql = pool.query.mock.calls[0][0];
    expect(sql).toContain('type = $2');
    expect(sql).toContain('>= $3::date');
    expect(sql).toContain('<= $4::date');
    expect(pool.query.mock.calls[0][1]).toEqual([USER_ID, 'expense', '2026-12-01', '2026-12-09']);
  });

  test('F07 page melebihi total halaman → 200 dengan daftar kosong', async () => {
    pool.query
      .mockResolvedValueOnce({ rows: [{ total: 12 }] })
      .mockResolvedValueOnce({ rows: [] });
    const res = createRes();
    await controller.listTransactions(makeReq({ query: { page: '99' } }), res);

    expect(res.status).toHaveBeenCalledWith(200);
    const payload = res.json.mock.calls[0][0];
    expect(payload.data).toEqual([]);
    expect(payload.pagination.currentPage).toBe(99);
    expect(payload.pagination.totalPages).toBe(2);
  });

  test('tidak ada data → totalPages 0', async () => {
    pool.query
      .mockResolvedValueOnce({ rows: [{ total: 0 }] })
      .mockResolvedValueOnce({ rows: [] });
    const res = createRes();
    await controller.listTransactions(makeReq(), res);
    expect(res.json.mock.calls[0][0].pagination.totalPages).toBe(0);
  });

  test('limit 100 atau category tidak dikenal → 400 tanpa query', async () => {
    const res1 = createRes();
    await controller.listTransactions(makeReq({ query: { limit: '100' } }), res1);
    expect(res1.status).toHaveBeenCalledWith(400);

    const res2 = createRes();
    await controller.listTransactions(makeReq({ query: { category: 'x' } }), res2);
    expect(res2.status).toHaveBeenCalledWith(400);
    expect(pool.query).not.toHaveBeenCalled();
  });

  test('error database → 500', async () => {
    pool.query.mockRejectedValue(new Error('db down'));
    const res = createRes();
    await controller.listTransactions(makeReq(), res);
    expect(res.status).toHaveBeenCalledWith(500);
  });
});

describe('getTransaction', () => {
  test('ID bukan UUID → 400', async () => {
    const res = createRes();
    await controller.getTransaction(makeReq({ params: { id: '123' } }), res);
    expect(res.status).toHaveBeenCalledWith(400);
  });

  test('tidak ada atau bukan milik user → 404 dan query memakai user dari token', async () => {
    pool.query.mockResolvedValue({ rows: [] });
    const res = createRes();
    await controller.getTransaction(makeReq({ params: { id: TX_ID } }), res);
    expect(res.status).toHaveBeenCalledWith(404);
    expect(pool.query.mock.calls[0][1]).toEqual([TX_ID, USER_ID]);
  });

  test('ditemukan → 200', async () => {
    pool.query.mockResolvedValue({ rows: [makeRow()] });
    const res = createRes();
    await controller.getTransaction(makeReq({ params: { id: TX_ID } }), res);
    expect(res.status).toHaveBeenCalledWith(200);
    expect(res.json.mock.calls[0][0].data.id).toBe(TX_ID);
  });
});

describe('updateTransaction', () => {
  const body = { type: 'expense', category: 'bbm', amount: 30000, title: 'Pertamax' };

  test('F08 ubah data milik sendiri → 200 dan filter pemilik dipakai', async () => {
    pool.query.mockResolvedValue({ rows: [expenseRow({ amount: 30000 })] });
    const res = createRes();
    await controller.updateTransaction(makeReq({ params: { id: TX_ID }, body }), res);

    expect(res.status).toHaveBeenCalledWith(200);
    const params = pool.query.mock.calls[0][1];
    expect(params[10]).toBe(TX_ID);
    expect(params[11]).toBe(USER_ID);
  });

  test('F09 ID tidak ada → 404', async () => {
    pool.query.mockResolvedValue({ rows: [] });
    const res = createRes();
    await controller.updateTransaction(makeReq({ params: { id: TX_ID }, body }), res);
    expect(res.status).toHaveBeenCalledWith(404);
  });

  test('input tidak valid → 400 tanpa query', async () => {
    const res = createRes();
    await controller.updateTransaction(makeReq({ params: { id: TX_ID }, body: {} }), res);
    expect(res.status).toHaveBeenCalledWith(400);
    expect(pool.query).not.toHaveBeenCalled();
  });

  test('ID bukan UUID → 400', async () => {
    const res = createRes();
    await controller.updateTransaction(makeReq({ params: { id: 'abc' }, body }), res);
    expect(res.status).toHaveBeenCalledWith(400);
  });
});

describe('deleteTransaction', () => {
  test('tidak ditemukan → 404', async () => {
    pool.query.mockResolvedValue({ rows: [] });
    const res = createRes();
    await controller.deleteTransaction(makeReq({ params: { id: TX_ID } }), res);
    expect(res.status).toHaveBeenCalledWith(404);
  });

  test('F10 berhasil dengan struk → 200 dan berkas di cloud ikut dihapus', async () => {
    pool.query.mockResolvedValue({ rows: [{ receipt_url: 'https://x/old.jpg' }] });
    const res = createRes();
    await controller.deleteTransaction(makeReq({ params: { id: TX_ID } }), res);
    expect(res.status).toHaveBeenCalledWith(200);
    expect(removeReceiptByUrl).toHaveBeenCalledWith('https://x/old.jpg');
  });

  test('F10 berhasil tanpa struk → tidak menyentuh storage', async () => {
    pool.query.mockResolvedValue({ rows: [{ receipt_url: null }] });
    const res = createRes();
    await controller.deleteTransaction(makeReq({ params: { id: TX_ID } }), res);
    expect(res.status).toHaveBeenCalledWith(200);
    expect(removeReceiptByUrl).not.toHaveBeenCalled();
  });
});

describe('uploadReceiptImage', () => {
  test('tanpa berkas → 400', async () => {
    const res = createRes();
    await controller.uploadReceiptImage(makeReq({ params: { id: TX_ID } }), res);
    expect(res.status).toHaveBeenCalledWith(400);
  });

  test('F13 isi berkas bukan gambar (skrip diberi nama .jpg) → 400 dan tidak diunggah', async () => {
    const res = createRes();
    const file = { buffer: Buffer.from('<script>alert(1)</script>') };
    await controller.uploadReceiptImage(makeReq({ params: { id: TX_ID }, file }), res);
    expect(res.status).toHaveBeenCalledWith(400);
    expect(saveReceipt).not.toHaveBeenCalled();
  });

  test('transaksi tidak ditemukan → 404 dan tidak mengunggah', async () => {
    pool.query.mockResolvedValue({ rows: [] });
    const res = createRes();
    await controller.uploadReceiptImage(
      makeReq({ params: { id: TX_ID }, file: { buffer: JPEG } }),
      res,
    );
    expect(res.status).toHaveBeenCalledWith(404);
    expect(saveReceipt).not.toHaveBeenCalled();
  });

  test('F11 gambar valid → 201, URL publik disimpan, berkas lama dihapus', async () => {
    pool.query
      .mockResolvedValueOnce({ rows: [{ receipt_url: 'https://x/old.jpg' }] })
      .mockResolvedValueOnce({ rows: [makeRow({ receipt_url: 'https://x/new.jpg' })] });
    saveReceipt.mockResolvedValue('https://x/new.jpg');
    const res = createRes();
    await controller.uploadReceiptImage(
      makeReq({ params: { id: TX_ID }, file: { buffer: JPEG } }),
      res,
    );

    expect(res.status).toHaveBeenCalledWith(201);
    expect(saveReceipt.mock.calls[0][0].contentType).toBe('image/jpeg');
    expect(saveReceipt.mock.calls[0][0].extension).toBe('jpg');
    expect(pool.query.mock.calls[1][1][0]).toBe('https://x/new.jpg');
    expect(removeReceiptByUrl).toHaveBeenCalledWith('https://x/old.jpg');
    expect(res.json.mock.calls[0][0].data.receipt_url).toBe('https://x/new.jpg');
  });

  test('gagal unggah ke cloud → 500 dan database tidak diubah', async () => {
    pool.query.mockResolvedValueOnce({ rows: [{ receipt_url: null }] });
    saveReceipt.mockRejectedValue(new Error('storage down'));
    const res = createRes();
    await controller.uploadReceiptImage(
      makeReq({ params: { id: TX_ID }, file: { buffer: JPEG } }),
      res,
    );
    expect(res.status).toHaveBeenCalledWith(500);
    expect(res.json).toHaveBeenCalledWith({
      message: 'Gagal mengunggah berkas ke penyimpanan cloud',
    });
    expect(pool.query).toHaveBeenCalledTimes(1);
  });
});
