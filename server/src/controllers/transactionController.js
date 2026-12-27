const pool = require('../config/db');
const serverError = require('../utils/serverError');
const { validateTransactionInput } = require('../utils/transactionValidation');
const { parsePagination, parseTransactionFilters, escapeLike } = require('../utils/query');
const { detectImageType } = require('../utils/imageType');
const { saveReceipt, removeReceiptByUrl } = require('../config/storage');

const UUID_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

// Server cloud berjalan di UTC, sedangkan "hari ini" driver mengikuti WIB.
const WIB_DATE = "(occurred_at AT TIME ZONE 'Asia/Jakarta')::date";

// Nama platform seperti yang tampil di aplikasi, agar pencarian "goride" menemukan order gojek.
const PLATFORM_LABEL_SQL =
  "(CASE platform WHEN 'gojek' THEN 'GoRide' WHEN 'grab' THEN 'GrabBike' " +
  "WHEN 'maxim' THEN 'Maxim' ELSE COALESCE(platform, '') END)";

const isUuid = (value) => typeof value === 'string' && UUID_REGEX.test(value);

const badId = (res) => res.status(400).json({ message: 'ID tidak valid' });
const notFound = (res) => res.status(404).json({ message: 'Data tidak ditemukan' });

// pg mengembalikan NUMERIC sebagai string, jadi diubah ke angka di sini.
const toTransaction = (row) => {
  const amount = Number(row.amount);
  const commissionPercent = Number(row.commission_percent);
  const commissionAmount = Math.round((amount * commissionPercent) / 100);
  const netAmount = amount - commissionAmount;
  return {
    id: row.id,
    type: row.type,
    category: row.category,
    platform: row.platform,
    amount,
    commission_percent: commissionPercent,
    commission_amount: commissionAmount,
    net_amount: netAmount,
    // Bentuk yang dipakai layar daftar aplikasi: pemasukan bersih (+), pengeluaran (-).
    signed_amount: row.type === 'income' ? netAmount : -amount,
    payment_method: row.payment_method,
    title: row.title,
    notes: row.notes,
    receipt_url: row.receipt_url,
    shift_id: row.shift_id,
    occurred_at: row.occurred_at,
    created_at: row.created_at,
    updated_at: row.updated_at,
  };
};

// GET /transactions?search=&type=&category=&platform=&date_from=&date_to=&page=&limit=
const listTransactions = async (req, res) => {
  const pagination = parsePagination(req.query);
  if (pagination.error) return res.status(400).json({ message: pagination.error });
  const parsed = parseTransactionFilters(req.query);
  if (parsed.error) return res.status(400).json({ message: parsed.error });

  const { page, limit } = pagination;
  const { filters } = parsed;

  const conditions = ['user_id = $1'];
  const params = [req.user.id];
  // Tanda ? diganti menjadi $n. Satu nilai boleh dipakai beberapa kali dalam satu kondisi.
  const addCondition = (template, value) => {
    params.push(value);
    conditions.push(template.replace(/\?/g, `$${params.length}`));
  };

  if (filters.type) addCondition('type = ?', filters.type);
  if (filters.category) addCondition('(category = ? OR platform = ?)', filters.category);
  if (filters.platform) addCondition('platform = ?', filters.platform);
  if (filters.shiftId) addCondition('shift_id = ?', filters.shiftId);
  if (filters.search) {
    addCondition(
      `(COALESCE(title, '') ILIKE ? OR COALESCE(notes, '') ILIKE ? OR category ILIKE ? ` +
        `OR COALESCE(platform, '') ILIKE ? OR ${PLATFORM_LABEL_SQL} ILIKE ?)`,
      `%${escapeLike(filters.search)}%`,
    );
  }
  if (filters.dateFrom) addCondition(`${WIB_DATE} >= ?::date`, filters.dateFrom);
  if (filters.dateTo) addCondition(`${WIB_DATE} <= ?::date`, filters.dateTo);

  const where = conditions.join(' AND ');
  const offset = (page - 1) * limit;

  try {
    const countResult = await pool.query(
      `SELECT COUNT(*)::int AS total FROM transactions WHERE ${where}`,
      params,
    );
    const dataResult = await pool.query(
      `SELECT * FROM transactions
       WHERE ${where}
       ORDER BY occurred_at DESC, created_at DESC
       LIMIT $${params.length + 1} OFFSET $${params.length + 2}`,
      [...params, limit, offset],
    );

    const totalRows = Number(countResult.rows[0].total);
    return res.status(200).json({
      data: dataResult.rows.map(toTransaction),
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

const getTransaction = async (req, res) => {
  const { id } = req.params;
  if (!isUuid(id)) return badId(res);

  try {
    const result = await pool.query('SELECT * FROM transactions WHERE id = $1 AND user_id = $2', [
      id,
      req.user.id,
    ]);
    if (result.rows.length === 0) return notFound(res);
    return res.status(200).json({ data: toTransaction(result.rows[0]) });
  } catch (err) {
    return serverError(res, err);
  }
};

// Shift yang ditautkan harus milik user yang sama.
const shiftNotOwned = async (shiftId, userId) => {
  if (!shiftId) return false;
  const found = await pool.query('SELECT 1 FROM shifts WHERE id = $1 AND user_id = $2', [
    shiftId,
    userId,
  ]);
  return found.rows.length === 0;
};

const createTransaction = async (req, res) => {
  const { error, value } = validateTransactionInput(req.body);
  if (error) return res.status(400).json({ message: error });

  try {
    if (await shiftNotOwned(value.shift_id, req.user.id)) {
      return res.status(400).json({ message: 'shift_id tidak ditemukan' });
    }
    const result = await pool.query(
      `INSERT INTO transactions
         (user_id, type, category, platform, amount, commission_percent,
          payment_method, title, notes, occurred_at, shift_id)
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, COALESCE($10::timestamptz, NOW()), $11)
       RETURNING *`,
      [
        req.user.id,
        value.type,
        value.category,
        value.platform,
        value.amount,
        value.commission_percent,
        value.payment_method,
        value.title,
        value.notes,
        value.occurred_at,
        value.shift_id,
      ],
    );
    return res
      .status(201)
      .json({ message: 'Data berhasil ditambahkan', data: toTransaction(result.rows[0]) });
  } catch (err) {
    // Token masih valid tetapi akunnya sudah dihapus dari database.
    if (err.code === '23503') {
      return res.status(401).json({ message: 'Akun tidak ditemukan, silakan login ulang' });
    }
    return serverError(res, err);
  }
};

const updateTransaction = async (req, res) => {
  const { id } = req.params;
  if (!isUuid(id)) return badId(res);
  const { error, value } = validateTransactionInput(req.body);
  if (error) return res.status(400).json({ message: error });

  try {
    if (await shiftNotOwned(value.shift_id, req.user.id)) {
      return res.status(400).json({ message: 'shift_id tidak ditemukan' });
    }
    const result = await pool.query(
      `UPDATE transactions
       SET type = $1, category = $2, platform = $3, amount = $4, commission_percent = $5,
           payment_method = $6, title = $7, notes = $8,
           occurred_at = COALESCE($9::timestamptz, occurred_at),
           shift_id = COALESCE($10, shift_id), updated_at = NOW()
       WHERE id = $11 AND user_id = $12
       RETURNING *`,
      [
        value.type,
        value.category,
        value.platform,
        value.amount,
        value.commission_percent,
        value.payment_method,
        value.title,
        value.notes,
        value.occurred_at,
        // shortcut: shift_id tidak bisa dikosongkan lewat PUT (null = biarkan), upgrade bila perlu "lepas dari shift".
        value.shift_id,
        id,
        req.user.id,
      ],
    );
    if (result.rows.length === 0) return notFound(res);
    return res
      .status(200)
      .json({ message: 'Data berhasil diperbarui', data: toTransaction(result.rows[0]) });
  } catch (err) {
    return serverError(res, err);
  }
};

const deleteTransaction = async (req, res) => {
  const { id } = req.params;
  if (!isUuid(id)) return badId(res);

  try {
    const result = await pool.query(
      'DELETE FROM transactions WHERE id = $1 AND user_id = $2 RETURNING receipt_url',
      [id, req.user.id],
    );
    if (result.rows.length === 0) return notFound(res);

    const receiptUrl = result.rows[0].receipt_url;
    if (receiptUrl) await removeReceiptByUrl(receiptUrl);

    return res.status(200).json({ message: 'Data berhasil dihapus' });
  } catch (err) {
    return serverError(res, err);
  }
};

// POST /transactions/:id/receipt  (multipart/form-data, field "receipt")
const uploadReceiptImage = async (req, res) => {
  const { id } = req.params;
  if (!isUuid(id)) return badId(res);
  if (!req.file) {
    return res.status(400).json({ message: 'Berkas "receipt" wajib diunggah' });
  }

  const image = detectImageType(req.file.buffer);
  if (!image) {
    return res
      .status(400)
      .json({ message: 'Isi berkas bukan gambar JPEG, PNG, atau WebP yang valid' });
  }

  try {
    const existing = await pool.query(
      'SELECT receipt_url FROM transactions WHERE id = $1 AND user_id = $2',
      [id, req.user.id],
    );
    if (existing.rows.length === 0) return notFound(res);

    let url;
    try {
      url = await saveReceipt({
        userId: req.user.id,
        transactionId: id,
        buffer: req.file.buffer,
        contentType: image.mime,
        extension: image.ext,
      });
    } catch (err) {
      return serverError(res, err, 'Gagal mengunggah berkas ke penyimpanan cloud');
    }

    const updated = await pool.query(
      `UPDATE transactions SET receipt_url = $1, updated_at = NOW()
       WHERE id = $2 AND user_id = $3 RETURNING *`,
      [url, id, req.user.id],
    );

    const oldUrl = existing.rows[0].receipt_url;
    if (oldUrl) await removeReceiptByUrl(oldUrl);

    return res
      .status(201)
      .json({ message: 'Struk berhasil diunggah', data: toTransaction(updated.rows[0]) });
  } catch (err) {
    return serverError(res, err);
  }
};

module.exports = {
  listTransactions,
  getTransaction,
  createTransaction,
  updateTransaction,
  deleteTransaction,
  uploadReceiptImage,
};
