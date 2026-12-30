const pool = require('../config/db');
const serverError = require('./serverError');
const { parsePagination, parseDateRange } = require('./query');
const { isUuid } = require('./uuid');

const DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;

const isDate = (value) =>
  typeof value === 'string' &&
  DATE_REGEX.test(value) &&
  new Date(`${value}T00:00:00Z`).toISOString().slice(0, 10) === value;

const isBlank = (value) => value === undefined || value === null || value === '';

// Satu aturan per kolom: { name, type, required, max, min, values, table, def, now }.
// type: text | int | num | bool | date | ts | enum | ref (ref = id baris milik user di `table`).
// Mengembalikan { error } atau { value }.
const checkField = (f, raw) => {
  const label = f.name;
  if (isBlank(raw)) {
    return f.required
      ? { error: `${label} wajib diisi` }
      : { value: f.def === undefined ? null : f.def };
  }
  const min = f.min === undefined ? 0 : f.min;
  const max = f.max === undefined ? 1000000000 : f.max;
  switch (f.type) {
    case 'text': {
      if (typeof raw !== 'string') return { error: `${label} harus berupa teks` };
      const text = raw.trim();
      const limit = f.max === undefined ? 150 : f.max;
      if (text.length > limit) return { error: `${label} maksimal ${limit} karakter` };
      if (!text) return f.required ? { error: `${label} wajib diisi` } : { value: null };
      if (f.pattern && !f.pattern.test(text)) return { error: `${label} ${f.patternMsg}` };
      return { value: text };
    }
    case 'int':
      if (!Number.isInteger(raw) || raw < min || raw > max) {
        return { error: `${label} harus bilangan bulat ${min} sampai ${max}` };
      }
      return { value: raw };
    case 'num':
      if (typeof raw !== 'number' || !Number.isFinite(raw) || raw < min || raw > max) {
        return { error: `${label} harus angka ${min} sampai ${max}` };
      }
      return { value: raw };
    case 'bool':
      return typeof raw === 'boolean'
        ? { value: raw }
        : { error: `${label} harus true atau false` };
    case 'date':
      return isDate(raw)
        ? { value: raw }
        : { error: `${label} harus berformat YYYY-MM-DD yang valid` };
    case 'ts':
      if (typeof raw !== 'string' || Number.isNaN(Date.parse(raw))) {
        return { error: `${label} harus tanggal ISO 8601 yang valid` };
      }
      return { value: new Date(raw).toISOString() };
    case 'enum':
      return f.values.includes(raw)
        ? { value: raw }
        : { error: `${label} harus salah satu dari: ${f.values.join(', ')}` };
    case 'list':
      if (!Array.isArray(raw) || !raw.every((v) => f.values.includes(v))) {
        return { error: `${label} harus daftar dari: ${f.values.join(', ')}` };
      }
      return { value: [...new Set(raw)] };
    case 'ref':
      return isUuid(raw) ? { value: raw } : { error: `${label} bukan ID yang valid` };
    default:
      return { error: `${label} tidak dikenali` };
  }
};

const validateBody = (fields, body, cross) => {
  const input = body && typeof body === 'object' ? body : {};
  const value = {};
  for (const f of fields) {
    const result = checkField(f, input[f.name]);
    if (result.error) return { error: result.error };
    value[f.name] = result.value;
  }
  const crossError = cross && cross(value);
  return crossError ? { error: crossError } : { value };
};

// pg memberi DATE sebagai objek Date tengah malam lokal, dan NUMERIC sebagai string.
const pad = (n) => String(n).padStart(2, '0');
const outValue = (f, v) => {
  if (v === null || v === undefined) return v;
  if (f.type === 'num') return Number(v);
  if (f.type === 'date' && v instanceof Date) {
    return `${v.getFullYear()}-${pad(v.getMonth() + 1)}-${pad(v.getDate())}`;
  }
  return v;
};

const placeholder = (f, i, update) => {
  if (f.type === 'ts') {
    if (!f.now) return `$${i}::timestamptz`;
    return update
      ? `COALESCE($${i}::timestamptz, ${f.name})`
      : `COALESCE($${i}::timestamptz, NOW())`;
  }
  return f.type === 'date' ? `$${i}::date` : `$${i}`;
};

const notFound = (res) => res.status(404).json({ message: 'Data tidak ditemukan' });

// Pabrik CRUD untuk tabel milik user (kolom user_id). Semua query dibatasi user_id pemilik token.
// cfg: { table, fields, order, filters, range, cross, extra, conflict, from, select, after }
// from/select: sumber dan kolom untuk GET (mis. JOIN agregat); after(row, userId): kerja tambahan setelah simpan.
const makeCrud = (cfg) => {
  const { table, fields, order, filters = [], range, cross, extra, conflict, after } = cfg;
  const { from = table, select = '*' } = cfg;

  const toJson = (row) => {
    const out = { id: row.id };
    for (const f of fields) out[f.name] = outValue(f, row[f.name]);
    out.created_at = row.created_at;
    out.updated_at = row.updated_at;
    return extra ? { ...out, ...extra(row) } : out;
  };

  const dbError = (res, err) => {
    // Token masih valid tetapi akunnya sudah dihapus dari database.
    if (err.code === '23503') {
      return res.status(401).json({ message: 'Akun tidak ditemukan, silakan login ulang' });
    }
    if (err.code === '23505' && conflict) return res.status(409).json({ message: conflict });
    if (err.code === '23514')
      return res.status(400).json({ message: 'Data melanggar aturan database' });
    return serverError(res, err);
  };

  // Pastikan setiap ref yang diisi memang milik user ini (mencegah menautkan data orang lain).
  const refsError = async (value, userId) => {
    for (const f of fields.filter((x) => x.type === 'ref' && value[x.name])) {
      const found = await pool.query(`SELECT 1 FROM ${f.table} WHERE id = $1 AND user_id = $2`, [
        value[f.name],
        userId,
      ]);
      if (found.rows.length === 0) return `${f.name} tidak ditemukan`;
    }
    return null;
  };

  const list = async (req, res) => {
    const pagination = parsePagination(req.query);
    if (pagination.error) return res.status(400).json({ message: pagination.error });
    const conditions = ['user_id = $1'];
    const params = [req.user.id];
    for (const name of filters) {
      if (isBlank(req.query[name])) continue;
      const field = fields.find((f) => f.name === name);
      // Query string selalu teks, jadi "true"/"false" diubah ke boolean dulu.
      const raw =
        field.type === 'bool' ? { true: true, false: false }[req.query[name]] : req.query[name];
      const result = checkField(
        { ...field, required: true },
        raw === undefined ? req.query[name] : raw,
      );
      if (result.error) return res.status(400).json({ message: result.error });
      params.push(result.value);
      conditions.push(`${name} = $${params.length}`);
    }
    if (range) {
      const dates = parseDateRange(req.query);
      if (dates.error) return res.status(400).json({ message: dates.error });
      const day = `(${range} AT TIME ZONE 'Asia/Jakarta')::date`;
      if (dates.dateFrom) {
        params.push(dates.dateFrom);
        conditions.push(`${day} >= $${params.length}::date`);
      }
      if (dates.dateTo) {
        params.push(dates.dateTo);
        conditions.push(`${day} <= $${params.length}::date`);
      }
    }
    const where = conditions.join(' AND ');
    const { page, limit } = pagination;
    try {
      const count = await pool.query(
        `SELECT COUNT(*)::int AS total FROM ${table} WHERE ${where}`,
        params,
      );
      const rows = await pool.query(
        `SELECT ${select} FROM ${from} WHERE ${where} ORDER BY ${order}
         LIMIT $${params.length + 1} OFFSET $${params.length + 2}`,
        [...params, limit, (page - 1) * limit],
      );
      const totalRows = Number(count.rows[0].total);
      return res.status(200).json({
        data: rows.rows.map(toJson),
        pagination: {
          currentPage: page,
          limit,
          totalRows,
          totalPages: Math.ceil(totalRows / limit),
        },
      });
    } catch (err) {
      return serverError(res, err);
    }
  };

  const get = async (req, res) => {
    if (!isUuid(req.params.id)) return res.status(400).json({ message: 'ID tidak valid' });
    try {
      const result = await pool.query(`SELECT ${select} FROM ${from} WHERE id = $1 AND user_id = $2`, [
        req.params.id,
        req.user.id,
      ]);
      if (result.rows.length === 0) return notFound(res);
      return res.status(200).json({ data: toJson(result.rows[0]) });
    } catch (err) {
      return serverError(res, err);
    }
  };

  const create = async (req, res) => {
    const { error, value } = validateBody(fields, req.body, cross);
    if (error) return res.status(400).json({ message: error });
    try {
      const refError = await refsError(value, req.user.id);
      if (refError) return res.status(400).json({ message: refError });
      const marks = fields.map((f, i) => placeholder(f, i + 2, false));
      const result = await pool.query(
        `INSERT INTO ${table} (user_id, ${fields.map((f) => f.name).join(', ')})
         VALUES ($1, ${marks.join(', ')}) RETURNING *`,
        [req.user.id, ...fields.map((f) => value[f.name])],
      );
      if (after) await after(result.rows[0], req.user.id);
      return res
        .status(201)
        .json({ message: 'Data berhasil ditambahkan', data: toJson(result.rows[0]) });
    } catch (err) {
      return dbError(res, err);
    }
  };

  const update = async (req, res) => {
    if (!isUuid(req.params.id)) return res.status(400).json({ message: 'ID tidak valid' });
    const { error, value } = validateBody(fields, req.body, cross);
    if (error) return res.status(400).json({ message: error });
    try {
      const refError = await refsError(value, req.user.id);
      if (refError) return res.status(400).json({ message: refError });
      const sets = fields.map((f, i) => `${f.name} = ${placeholder(f, i + 3, true)}`);
      const result = await pool.query(
        `UPDATE ${table} SET ${sets.join(', ')}, updated_at = NOW()
         WHERE id = $1 AND user_id = $2 RETURNING *`,
        [req.params.id, req.user.id, ...fields.map((f) => value[f.name])],
      );
      if (result.rows.length === 0) return notFound(res);
      if (after) await after(result.rows[0], req.user.id);
      return res
        .status(200)
        .json({ message: 'Data berhasil diperbarui', data: toJson(result.rows[0]) });
    } catch (err) {
      return dbError(res, err);
    }
  };

  const remove = async (req, res) => {
    if (!isUuid(req.params.id)) return res.status(400).json({ message: 'ID tidak valid' });
    try {
      const result = await pool.query(
        `DELETE FROM ${table} WHERE id = $1 AND user_id = $2 RETURNING id`,
        [req.params.id, req.user.id],
      );
      if (result.rows.length === 0) return notFound(res);
      return res.status(200).json({ message: 'Data berhasil dihapus' });
    } catch (err) {
      return serverError(res, err);
    }
  };

  return { list, get, create, update, remove, toJson };
};

// Pasang 5 rute CRUD standar. Rute khusus (mis. /active) dipasang SEBELUM ini agar tidak tertangkap '/:id'.
const mountCrud = (router, crud) => {
  router.get('/', crud.list);
  router.post('/', crud.create);
  router.get('/:id', crud.get);
  router.put('/:id', crud.update);
  router.delete('/:id', crud.remove);
  return router;
};

module.exports = { makeCrud, mountCrud, checkField, validateBody, isUuid, isBlank, notFound };
