jest.mock('../../src/config/db', () => ({ query: jest.fn() }));
jest.mock('../../src/config/storage', () => ({
  saveAvatar: jest.fn(),
  removeReceiptByUrl: jest.fn(),
}));
jest.mock('@sentry/node', () => ({ captureException: jest.fn() }));

const bcrypt = require('bcryptjs');
const pool = require('../../src/config/db');
const {
  getMe,
  updateMe,
  changePassword,
  uploadAvatar,
} = require('../../src/controllers/profileController');
const { saveAvatar, removeReceiptByUrl } = require('../../src/config/storage');
const { createRes } = require('../helpers/mockRes');

const req = (body = {}) => ({ user: { id: 'u1' }, body });

beforeEach(() => {
  pool.query.mockReset();
  saveAvatar.mockReset();
  removeReceiptByUrl.mockReset();
  jest.spyOn(console, 'error').mockImplementation(() => {});
});
afterEach(() => jest.restoreAllMocks());

describe('GET /auth/me', () => {
  test('mengembalikan profil dari tabel users', async () => {
    pool.query.mockResolvedValueOnce({
      rows: [{ id: 'u1', name: 'A', email: 'a@x.id', phone: null }],
    });
    const res = createRes();
    await getMe(req(), res);
    expect(res.json.mock.calls[0][0].user).toMatchObject({ name: 'A', email: 'a@x.id' });
  });
  test('akun sudah dihapus → 401', async () => {
    pool.query.mockResolvedValueOnce({ rows: [] });
    const res = createRes();
    await getMe(req(), res);
    expect(res.status).toHaveBeenCalledWith(401);
  });
});

describe('PUT /auth/me', () => {
  test('hanya kunci yang dikirim yang diubah; nilai kosong mengosongkan kolom', async () => {
    pool.query.mockResolvedValueOnce({ rows: [{ id: 'u1' }] });
    const res = createRes();
    await updateMe(req({ phone: '', area_narik: 'Kediri' }), res);
    const [sql, params] = pool.query.mock.calls[0];
    expect(sql).toContain('phone = $2, area_narik = $3');
    expect(sql).not.toContain('name =');
    expect(params).toEqual(['u1', null, 'Kediri']);
  });
  test.each([
    [{}, 'Tidak ada data yang diubah'],
    [{ name: '   ' }, 'name wajib diisi'],
    [{ phone: '12ab' }, 'phone harus 8 sampai 15 digit, boleh diawali +'],
    [{ avatar_url: 'http://x.id/a.png' }, 'avatar_url harus tautan https'],
    [{ area_narik: 'x'.repeat(101) }, 'area_narik maksimal 100 karakter'],
  ])('menolak %j', async (body, message) => {
    const res = createRes();
    await updateMe(req(body), res);
    expect(res.status).toHaveBeenCalledWith(400);
    expect(res.json).toHaveBeenCalledWith({ message });
    expect(pool.query).not.toHaveBeenCalled();
  });
});

describe('PUT /auth/password', () => {
  const hash = bcrypt.hashSync('lamapassword', 4);

  test('kata sandi lama salah → 400 (bukan 401, agar aplikasi tidak menganggap sesi habis)', async () => {
    pool.query.mockResolvedValueOnce({ rows: [{ password: hash }] });
    const res = createRes();
    await changePassword(req({ current_password: 'salahsalah', new_password: 'barubaru123' }), res);
    expect(res.status).toHaveBeenCalledWith(400);
    expect(res.json).toHaveBeenCalledWith({ message: 'Kata sandi lama salah' });
    expect(pool.query).toHaveBeenCalledTimes(1);
  });

  test('benar → menyimpan hash baru, bukan teks asli', async () => {
    pool.query.mockResolvedValueOnce({ rows: [{ password: hash }] }).mockResolvedValueOnce({});
    const res = createRes();
    await changePassword(
      req({ current_password: 'lamapassword', new_password: 'barubaru123' }),
      res,
    );
    expect(res.status).toHaveBeenCalledWith(200);
    const saved = pool.query.mock.calls[1][1][0];
    expect(saved).not.toBe('barubaru123');
    expect(bcrypt.compareSync('barubaru123', saved)).toBe(true);
  });

  test.each([
    [{ current_password: 'a' }, 'Kata sandi lama dan baru wajib diisi'],
    [{ current_password: 1, new_password: 2 }, 'Kata sandi harus berupa teks'],
    [{ current_password: 'lamapassword', new_password: 'pendek' }, 'Password minimal 8 karakter'],
    [
      { current_password: 'lamapassword', new_password: 'x'.repeat(73) },
      'Password maksimal 72 karakter',
    ],
    [
      { current_password: 'samasama12', new_password: 'samasama12' },
      'Kata sandi baru harus berbeda dari yang lama',
    ],
  ])('menolak %j', async (body, message) => {
    const res = createRes();
    await changePassword(req(body), res);
    expect(res.status).toHaveBeenCalledWith(400);
    expect(res.json).toHaveBeenCalledWith({ message });
  });
});

describe('POST /auth/me/avatar', () => {
  const JPEG = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0, 0, 0, 0, 0, 0, 0, 0]);
  const withFile = (buffer) => ({ ...req(), file: buffer ? { buffer } : undefined });

  test('tanpa berkas → 400; isi bukan gambar → 400; tidak menyentuh storage', async () => {
    const none = createRes();
    await uploadAvatar(withFile(null), none);
    expect(none.status).toHaveBeenCalledWith(400);
    const fake = createRes();
    await uploadAvatar(withFile(Buffer.from('MZ bukan gambar')), fake);
    expect(fake.status).toHaveBeenCalledWith(400);
    expect(saveAvatar).not.toHaveBeenCalled();
  });

  test('berhasil → avatar_url diperbarui dan foto lama dihapus', async () => {
    pool.query
      .mockResolvedValueOnce({ rows: [{ avatar_url: 'https://x/old.jpg' }] })
      .mockResolvedValueOnce({ rows: [{ id: 'u1', avatar_url: 'https://x/new.jpg' }] });
    saveAvatar.mockResolvedValue('https://x/new.jpg');
    const res = createRes();
    await uploadAvatar(withFile(JPEG), res);
    expect(saveAvatar.mock.calls[0][0]).toMatchObject({ userId: 'u1', contentType: 'image/jpeg' });
    expect(pool.query.mock.calls[1][1]).toEqual(['https://x/new.jpg', 'u1']);
    expect(removeReceiptByUrl).toHaveBeenCalledWith('https://x/old.jpg');
    expect(res.status).toHaveBeenCalledWith(200);
    expect(res.json.mock.calls[0][0].user.avatar_url).toBe('https://x/new.jpg');
  });

  test('akun sudah dihapus → 401; storage gagal → 500 dan kolom tidak diubah', async () => {
    pool.query.mockResolvedValueOnce({ rows: [] });
    const gone = createRes();
    await uploadAvatar(withFile(JPEG), gone);
    expect(gone.status).toHaveBeenCalledWith(401);

    pool.query.mockResolvedValueOnce({ rows: [{ avatar_url: null }] });
    saveAvatar.mockRejectedValue(new Error('storage down'));
    const res = createRes();
    await uploadAvatar(withFile(JPEG), res);
    expect(res.status).toHaveBeenCalledWith(500);
    expect(pool.query).toHaveBeenCalledTimes(2);
  });
});
