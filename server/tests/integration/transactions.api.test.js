// Tes integrasi API transaksi (skenario F01-F13 pada docs/test_matrix.md).
// Memanggil route asli lewat Supertest dan database PostgreSQL uji sungguhan.
// Wajib mengisi TEST_DATABASE_URL (database uji, BUKAN database produksi).
// Tanpa variabel itu, seluruh berkas ini dilewati sehingga `npm test` biasa tetap hijau.
const fs = require('fs');
const path = require('path');
const express = require('express');
const request = require('supertest');

const TEST_DB_URL = process.env.TEST_DATABASE_URL;
const describeIf = TEST_DB_URL ? describe : describe.skip;

// Pool uji menggantikan pool produksi (yang memaksa SSL). SSL hanya dipakai jika diminta URL.
jest.mock('../../src/config/db', () => {
  const { Pool: TestPool } = require('pg');
  const url = process.env.TEST_DATABASE_URL;
  return new TestPool({
    connectionString: url,
    ssl: url && /sslmode=require/.test(url) ? { rejectUnauthorized: false } : false,
  });
});

// Unggah ke Supabase Storage tidak dipanggil dari tes: yang diuji validasi dan pembaruan DB.
jest.mock('../../src/config/storage', () => ({
  saveReceipt: jest.fn(
    async ({ transactionId, extension }) => `https://storage.test/${transactionId}.${extension}`,
  ),
  removeReceiptByUrl: jest.fn(async () => undefined),
}));

const PNG = Buffer.concat([
  Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
  Buffer.alloc(64),
]);
const EMAIL_PREFIX = 'it_tx_';

describeIf('API transaksi (integrasi, F01-F13)', () => {
  let app;
  let pool;
  let token;
  let otherToken;

  const sample = (over = {}) => ({
    type: 'income',
    category: 'order',
    platform: 'gojek',
    amount: 20000,
    commission_percent: 20,
    payment_method: 'tunai',
    title: 'Order GoRide Kampus',
    ...over,
  });
  const auth = (t = token) => ({ Authorization: `Bearer ${t}` });
  const create = (body, t = token) =>
    request(app).post('/api/v1/transactions').set(auth(t)).send(body);

  const makeUser = async (label) => {
    const email = `${EMAIL_PREFIX}${label}_${Date.now()}@example.com`;
    const password = 'Passw0rd!test';
    await request(app).post('/api/v1/auth/register').send({ name: 'IT Tester', email, password });
    const login = await request(app).post('/api/v1/auth/login').send({ email, password });
    return login.body.token;
  };

  beforeAll(async () => {
    pool = require('../../src/config/db');
    const schema = fs
      .readFileSync(path.join(__dirname, '../../../docs/database_schema.sql'), 'utf8')
      .replace('CREATE TABLE users', 'CREATE TABLE IF NOT EXISTS users');
    await pool.query(schema);

    app = express();
    app.use(express.json());
    app.use('/api/v1/auth', require('../../src/routes/authRoutes'));
    app.use('/api/v1/transactions', require('../../src/routes/transactionRoutes'));

    token = await makeUser('a');
    otherToken = await makeUser('b');
  });

  afterAll(async () => {
    if (pool) {
      await pool.query('DELETE FROM users WHERE email LIKE $1', [`${EMAIL_PREFIX}%`]);
      await pool.end();
    }
  });

  test('F01 buat data valid -> 201 dan tersimpan', async () => {
    const res = await create(sample());
    expect(res.status).toBe(201);
    expect(res.body.data).toMatchObject({
      amount: 20000,
      commission_amount: 4000,
      net_amount: 16000,
    });
    const get = await request(app).get(`/api/v1/transactions/${res.body.data.id}`).set(auth());
    expect(get.status).toBe(200);
    expect(get.body.data.title).toBe('Order GoRide Kampus');
  });

  test('F02 field wajib kosong -> 400', async () => {
    const res = await create({ type: 'income' });
    expect(res.status).toBe(400);
    expect(res.body.message).toMatch(/amount/i);
  });

  test('F03 tanpa token -> 401', async () => {
    const res = await request(app).post('/api/v1/transactions').send(sample());
    expect(res.status).toBe(401);
  });

  describe('daftar, pencarian, filter, paginasi', () => {
    beforeAll(async () => {
      await pool.query(
        'DELETE FROM transactions WHERE user_id = (SELECT id FROM users WHERE email LIKE $1)',
        [`${EMAIL_PREFIX}a_%`],
      );
      const rows = [
        sample({ title: 'Order Kampus UMN', platform: 'grab' }),
        sample({ title: 'Order Stasiun', platform: 'gojek' }),
        sample({ title: 'Order Mall', platform: 'maxim' }),
        { type: 'expense', category: 'bbm', amount: 25000, title: 'Isi Pertalite' },
        { type: 'expense', category: 'parkir', amount: 3000, title: 'Parkir Mall' },
      ];
      for (const r of rows) await create(r);
    });

    test('F04 page dan limit -> metadata paginasi', async () => {
      const res = await request(app).get('/api/v1/transactions?page=1&limit=2').set(auth());
      expect(res.status).toBe(200);
      expect(res.body.data).toHaveLength(2);
      expect(res.body.pagination).toEqual({
        currentPage: 1,
        limit: 2,
        totalRows: 5,
        totalPages: 3,
      });
    });

    test('F05 pencarian tidak membedakan huruf besar/kecil', async () => {
      const res = await request(app).get('/api/v1/transactions?search=KAMPUS').set(auth());
      expect(res.status).toBe(200);
      expect(res.body.data).toHaveLength(1);
      expect(res.body.data[0].title).toBe('Order Kampus UMN');
    });

    test('F06 filter category', async () => {
      const res = await request(app).get('/api/v1/transactions?category=bbm').set(auth());
      expect(res.status).toBe(200);
      expect(res.body.data).toHaveLength(1);
      expect(res.body.data.every((t) => t.category === 'bbm')).toBe(true);
    });

    test('F07 page melebihi total halaman -> daftar kosong', async () => {
      const res = await request(app).get('/api/v1/transactions?page=99&limit=2').set(auth());
      expect(res.status).toBe(200);
      expect(res.body.data).toEqual([]);
      expect(res.body.pagination.totalPages).toBe(3);
    });

    test('data pengguna lain tidak terlihat', async () => {
      const res = await request(app).get('/api/v1/transactions').set(auth(otherToken));
      expect(res.status).toBe(200);
      expect(res.body.pagination.totalRows).toBe(0);
    });
  });

  test('F08 ubah data milik sendiri -> 200', async () => {
    const created = await create(sample({ title: 'Sebelum' }));
    const res = await request(app)
      .put(`/api/v1/transactions/${created.body.data.id}`)
      .set(auth())
      .send(sample({ title: 'Sesudah', amount: 30000 }));
    expect(res.status).toBe(200);
    expect(res.body.data).toMatchObject({ title: 'Sesudah', amount: 30000 });
  });

  test('F09 ubah dengan ID yang tidak ada -> 404', async () => {
    const res = await request(app)
      .put('/api/v1/transactions/00000000-0000-4000-8000-000000000000')
      .set(auth())
      .send(sample());
    expect(res.status).toBe(404);
  });

  test('F10 hapus data -> 200 dan hilang dari daftar', async () => {
    const created = await create(sample({ title: 'Akan Dihapus' }));
    const id = created.body.data.id;
    const del = await request(app).delete(`/api/v1/transactions/${id}`).set(auth());
    expect(del.status).toBe(200);
    const get = await request(app).get(`/api/v1/transactions/${id}`).set(auth());
    expect(get.status).toBe(404);
  });

  describe('unggah struk', () => {
    let id;
    beforeAll(async () => {
      id = (await create(sample({ title: 'Dengan Struk' }))).body.data.id;
    });

    test('F11 gambar valid -> 201 dengan URL', async () => {
      const res = await request(app)
        .post(`/api/v1/transactions/${id}/receipt`)
        .set(auth())
        .attach('receipt', PNG, { filename: 'struk.png', contentType: 'image/png' });
      expect(res.status).toBe(201);
      expect(res.body.data.receipt_url).toBe(`https://storage.test/${id}.png`);
    });

    test('F12 lebih dari 2 MB -> 400', async () => {
      const big = Buffer.concat([PNG, Buffer.alloc(2 * 1024 * 1024)]);
      const res = await request(app)
        .post(`/api/v1/transactions/${id}/receipt`)
        .set(auth())
        .attach('receipt', big, { filename: 'besar.png', contentType: 'image/png' });
      expect(res.status).toBe(400);
      expect(res.body.message).toMatch(/2 MB/);
    });

    test('F13 tipe berkas tidak diizinkan -> 400', async () => {
      const res = await request(app)
        .post(`/api/v1/transactions/${id}/receipt`)
        .set(auth())
        .attach('receipt', Buffer.from('%PDF-1.4'), {
          filename: 'a.pdf',
          contentType: 'application/pdf',
        });
      expect(res.status).toBe(400);
    });
  });
});
