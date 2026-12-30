const pool = require('../config/db');
const serverError = require('../utils/serverError');
const { hashPassword, comparePassword } = require('../utils/password');
const { checkField } = require('../utils/resource');

const PROFILE_COLUMNS = 'id, name, email, role, phone, area_narik, avatar_url, created_at';

// Kolom yang boleh diubah user. Email tidak termasuk (identitas login).
const EDITABLE = [
  { name: 'name', type: 'text', required: true, max: 100 },
  {
    name: 'phone',
    type: 'text',
    max: 20,
    pattern: /^\+?\d{8,15}$/,
    patternMsg: 'harus 8 sampai 15 digit, boleh diawali +',
  },
  { name: 'area_narik', type: 'text', max: 100 },
  {
    name: 'avatar_url',
    type: 'text',
    max: 500,
    pattern: /^https:\/\/\S+$/,
    patternMsg: 'harus tautan https',
  },
];

const accountGone = (res) =>
  res.status(401).json({ message: 'Akun tidak ditemukan, silakan login ulang' });

// GET /auth/me → profil lengkap dari tabel users.
const getMe = async (req, res) => {
  try {
    const result = await pool.query(`SELECT ${PROFILE_COLUMNS} FROM users WHERE id = $1`, [
      req.user.id,
    ]);
    if (result.rows.length === 0) return accountGone(res);
    return res.status(200).json({ message: 'Token valid', user: result.rows[0] });
  } catch (err) {
    return serverError(res, err);
  }
};

// PUT /auth/me → ubah sebagian: hanya kunci yang dikirim yang berubah; nilai kosong mengosongkan kolom.
const updateMe = async (req, res) => {
  const body = req.body && typeof req.body === 'object' ? req.body : {};
  const sets = [];
  const params = [req.user.id];
  for (const field of EDITABLE.filter((f) => body[f.name] !== undefined)) {
    const result = checkField(field, body[field.name]);
    if (result.error) return res.status(400).json({ message: result.error });
    params.push(result.value);
    sets.push(`${field.name} = $${params.length}`);
  }
  if (sets.length === 0) return res.status(400).json({ message: 'Tidak ada data yang diubah' });
  try {
    const result = await pool.query(
      `UPDATE users SET ${sets.join(', ')} WHERE id = $1 RETURNING ${PROFILE_COLUMNS}`,
      params,
    );
    if (result.rows.length === 0) return accountGone(res);
    return res.status(200).json({ message: 'Profil diperbarui', user: result.rows[0] });
  } catch (err) {
    return serverError(res, err);
  }
};

// PUT /auth/password. Kata sandi lama salah = 400, BUKAN 401: aplikasi menganggap 401 sebagai sesi habis.
// shortcut: token lama tetap berlaku sampai kedaluwarsa (24 jam); upgrade ke token_version bila perlu.
const changePassword = async (req, res) => {
  const { current_password: current, new_password: next } = req.body || {};
  if (!current || !next) {
    return res.status(400).json({ message: 'Kata sandi lama dan baru wajib diisi' });
  }
  if (typeof current !== 'string' || typeof next !== 'string') {
    return res.status(400).json({ message: 'Kata sandi harus berupa teks' });
  }
  if (next.length < 8) return res.status(400).json({ message: 'Password minimal 8 karakter' });
  if (Buffer.byteLength(next) > 72) {
    return res.status(400).json({ message: 'Password maksimal 72 karakter' });
  }
  if (next === current) {
    return res.status(400).json({ message: 'Kata sandi baru harus berbeda dari yang lama' });
  }
  try {
    const found = await pool.query('SELECT password FROM users WHERE id = $1', [req.user.id]);
    if (found.rows.length === 0) return accountGone(res);
    if (!(await comparePassword(current, found.rows[0].password))) {
      return res.status(400).json({ message: 'Kata sandi lama salah' });
    }
    await pool.query('UPDATE users SET password = $1 WHERE id = $2', [
      await hashPassword(next),
      req.user.id,
    ]);
    return res.status(200).json({ message: 'Kata sandi diperbarui' });
  } catch (err) {
    return serverError(res, err);
  }
};

module.exports = { getMe, updateMe, changePassword };
