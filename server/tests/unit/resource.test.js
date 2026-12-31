jest.mock('../../src/config/db', () => ({ query: jest.fn() }));
jest.mock('@sentry/node', () => ({ captureException: jest.fn() }));

const pool = require('../../src/config/db');
const { validateBody, makeCrud } = require('../../src/utils/resource');
const { fuelLogs, serviceReminders, vehicles } = require('../../src/controllers/vehicleController');
const { createRes } = require('../helpers/mockRes');

const UID = '11111111-1111-4111-8111-111111111111';
const VID = '22222222-2222-4222-8222-222222222222';
const req = (over = {}) => ({ user: { id: UID }, params: {}, query: {}, body: {}, ...over });

beforeEach(() => {
  pool.query.mockReset();
  jest.spyOn(console, 'error').mockImplementation(() => {});
});
afterEach(() => jest.restoreAllMocks());

describe('validateBody', () => {
  const fields = [
    { name: 'name', type: 'text', required: true, max: 5 },
    { name: 'n', type: 'int', def: 0, max: 10 },
    { name: 'k', type: 'enum', values: ['a', 'b'] },
    { name: 'd', type: 'date' },
  ];
  test('menerima data benar dan memakai default', () => {
    expect(validateBody(fields, { name: ' abc ', k: 'a' }).value).toEqual({
      name: 'abc',
      n: 0,
      k: 'a',
      d: null,
    });
  });
  test.each([
    [{}, 'name wajib diisi'],
    [{ name: 'abcdef' }, 'name maksimal 5 karakter'],
    [{ name: 'a', n: 1.5 }, 'n harus bilangan bulat 0 sampai 10'],
    [{ name: 'a', k: 'z' }, 'k harus salah satu dari: a, b'],
    [{ name: 'a', d: '2026-02-30' }, 'd harus berformat YYYY-MM-DD yang valid'],
    [{ name: 5 }, 'name harus berupa teks'],
  ])('menolak %j', (body, message) => {
    expect(validateBody(fields, body).error).toBe(message);
  });
});

describe('CRUD kendaraan (query terbatas pada user_id)', () => {
  test('create mengirim user_id dari token, bukan dari body', async () => {
    pool.query.mockResolvedValueOnce({
      rows: [{ id: VID, name: 'Vario', plate: null, odometer_km: 0, standard_km_per_l: '42.00' }],
    });
    const res = createRes();
    await vehicles.create(
      req({ body: { name: 'Vario', user_id: 'x', standard_km_per_l: 42 } }),
      res,
    );
    expect(pool.query.mock.calls[0][1][0]).toBe(UID);
    expect(res.status).toHaveBeenCalledWith(201);
    expect(res.json.mock.calls[0][0].data.standard_km_per_l).toBe(42);
  });

  test('get milik user lain → 404 dan ID rusak → 400', async () => {
    pool.query.mockResolvedValueOnce({ rows: [] });
    const res = createRes();
    await vehicles.get(req({ params: { id: VID } }), res);
    expect(res.status).toHaveBeenCalledWith(404);
    const bad = createRes();
    await vehicles.get(req({ params: { id: 'abc' } }), bad);
    expect(bad.status).toHaveBeenCalledWith(400);
  });

  test('ref ke kendaraan orang lain ditolak 400 tanpa INSERT', async () => {
    pool.query.mockResolvedValueOnce({ rows: [] }); // cek kepemilikan vehicle_id
    const res = createRes();
    await serviceReminders.create(req({ body: { vehicle_id: VID, name: 'Oli' } }), res);
    expect(res.status).toHaveBeenCalledWith(400);
    expect(res.json).toHaveBeenCalledWith({ message: 'vehicle_id tidak ditemukan' });
    expect(pool.query).toHaveBeenCalledTimes(1);
  });

  test('FK user hilang → 401, constraint check → 400, unique → 409', async () => {
    const make = (code, conflict) =>
      makeCrud({
        table: 't',
        order: 'id',
        conflict,
        fields: [{ name: 'a', type: 'text' }],
      });
    for (const [code, status, conflict] of [
      ['23503', 401],
      ['23514', 400],
      ['23505', 409, 'dup'],
    ]) {
      pool.query.mockRejectedValueOnce(Object.assign(new Error('x'), { code }));
      const res = createRes();
      await make(code, conflict).create(req({ body: { a: 'x' } }), res);
      expect(res.status).toHaveBeenCalledWith(status);
    }
  });
});

describe('catatan BBM', () => {
  test('liter diturunkan dari nominal / harga per liter', async () => {
    pool.query.mockResolvedValueOnce({
      rows: [{ id: VID, fuel_type: 'pertalite', price_per_liter: 10000, amount: 25000 }],
    });
    const res = createRes();
    await fuelLogs.create(
      req({ body: { fuel_type: 'pertalite', price_per_liter: 10000, amount: 25000 } }),
      res,
    );
    expect(res.json.mock.calls[0][0].data.liters).toBe(2.5);
  });

  test('jenis BBM tidak dikenal ditolak; filter vehicle_id rusak → 400', async () => {
    const res = createRes();
    await fuelLogs.create(
      req({ body: { fuel_type: 'solar', price_per_liter: 1, amount: 1 } }),
      res,
    );
    expect(res.status).toHaveBeenCalledWith(400);
    const list = createRes();
    await fuelLogs.list(req({ query: { vehicle_id: 'x' } }), list);
    expect(list.status).toHaveBeenCalledWith(400);
  });
});

describe('kolom tambahan', () => {
  test('list daftar platform: duplikat dibuang, nilai asing ditolak', () => {
    const fields = [{ name: 'p', type: 'list', values: ['gojek', 'grab'] }];
    expect(validateBody(fields, { p: ['grab', 'grab'] }).value.p).toEqual(['grab']);
    expect(validateBody(fields, { p: ['ojek'] }).error).toBe('p harus daftar dari: gojek, grab');
    expect(validateBody(fields, { p: 'grab' }).error).toBeDefined();
  });

  test('motor utama baru mengosongkan flag pada motor lain milik user yang sama', async () => {
    pool.query
      .mockResolvedValueOnce({ rows: [{ id: VID, name: 'Vario', is_primary: true }] })
      .mockResolvedValueOnce({ rows: [] });
    const res = createRes();
    await vehicles.create(req({ body: { name: 'Vario', is_primary: true } }), res);
    expect(res.status).toHaveBeenCalledWith(201);
    expect(pool.query.mock.calls[1][1]).toEqual([UID, VID]);
  });

  test('motor biasa tidak memicu query tambahan', async () => {
    pool.query.mockResolvedValueOnce({ rows: [{ id: VID, name: 'Vario', is_primary: false }] });
    await vehicles.create(req({ body: { name: 'Vario' } }), createRes());
    expect(pool.query).toHaveBeenCalledTimes(1);
  });
});
