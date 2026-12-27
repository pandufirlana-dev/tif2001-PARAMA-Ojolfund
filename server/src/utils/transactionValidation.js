const { isUuid } = require('./uuid');

const TYPES = ['income', 'expense'];
const INCOME_CATEGORIES = ['order', 'tip', 'bonus'];
const EXPENSE_CATEGORIES = ['bbm', 'parkir', 'makan', 'paket_data', 'servis', 'lainnya'];
const ALL_CATEGORIES = [...INCOME_CATEGORIES, ...EXPENSE_CATEGORIES];
const PLATFORMS = ['gojek', 'grab', 'maxim', 'lainnya'];
const PAYMENT_METHODS = ['tunai', 'dompet', 'qris', 'debit'];
const MAX_AMOUNT = 1000000000;
const MAX_TITLE_LENGTH = 150;
const MAX_NOTES_LENGTH = 500;

const isBlank = (value) => value === undefined || value === null || value === '';

// Mengembalikan { error } atau { value } (data yang sudah bersih).
const validateTransactionInput = (body) => {
  const input = body && typeof body === 'object' ? body : {};
  const { type, platform, amount, title, notes } = input;

  if (!TYPES.includes(type)) {
    return { error: 'Type harus "income" atau "expense"' };
  }

  // Pemasukan boleh tanpa category (bawaan "order"); pengeluaran wajib memilih kategori.
  let category = input.category;
  if (type === 'income') {
    if (isBlank(category)) category = 'order';
    if (!INCOME_CATEGORIES.includes(category)) {
      return { error: `Category untuk income harus salah satu dari: ${INCOME_CATEGORIES.join(', ')}` };
    }
  } else if (!EXPENSE_CATEGORIES.includes(category)) {
    return { error: `Category untuk expense harus salah satu dari: ${EXPENSE_CATEGORIES.join(', ')}` };
  }

  if (!Number.isInteger(amount) || amount <= 0 || amount > MAX_AMOUNT) {
    return { error: 'Amount harus bilangan bulat positif (rupiah) dan maksimal 1.000.000.000' };
  }

  const paymentMethod = isBlank(input.payment_method) ? 'tunai' : input.payment_method;
  if (!PAYMENT_METHODS.includes(paymentMethod)) {
    return { error: `Payment_method harus salah satu dari: ${PAYMENT_METHODS.join(', ')}` };
  }

  let platformValue = null;
  let commission = 0;
  if (type === 'income') {
    if (!isBlank(platform)) {
      if (!PLATFORMS.includes(platform)) {
        return { error: `Platform harus salah satu dari: ${PLATFORMS.join(', ')}` };
      }
      platformValue = platform;
    }
    const rawCommission = input.commission_percent;
    if (!isBlank(rawCommission)) {
      if (
        typeof rawCommission !== 'number' ||
        !Number.isFinite(rawCommission) ||
        rawCommission < 0 ||
        rawCommission > 100
      ) {
        return { error: 'Commission_percent harus angka antara 0 dan 100' };
      }
      commission = rawCommission;
    }
  }

  const cleanText = (raw, label, max) => {
    if (isBlank(raw)) return { text: null };
    if (typeof raw !== 'string') return { error: `${label} harus berupa teks` };
    const trimmed = raw.trim();
    if (trimmed.length > max) return { error: `${label} maksimal ${max} karakter` };
    return { text: trimmed.length > 0 ? trimmed : null };
  };

  const titleResult = cleanText(title, 'Title', MAX_TITLE_LENGTH);
  if (titleResult.error) return { error: titleResult.error };
  const notesResult = cleanText(notes, 'Notes', MAX_NOTES_LENGTH);
  if (notesResult.error) return { error: notesResult.error };

  let occurredAt = null;
  if (!isBlank(input.occurred_at)) {
    if (typeof input.occurred_at !== 'string' || Number.isNaN(Date.parse(input.occurred_at))) {
      return { error: 'Occurred_at harus tanggal ISO 8601 yang valid' };
    }
    occurredAt = new Date(input.occurred_at).toISOString();
  }

  // shift_id opsional; kepemilikannya dicek di controller.
  if (!isBlank(input.shift_id) && !isUuid(input.shift_id)) {
    return { error: 'Shift_id bukan ID yang valid' };
  }

  return {
    value: {
      type,
      category,
      platform: platformValue,
      amount,
      commission_percent: commission,
      payment_method: paymentMethod,
      title: titleResult.text,
      notes: notesResult.text,
      occurred_at: occurredAt,
      shift_id: isBlank(input.shift_id) ? null : input.shift_id,
    },
  };
};

module.exports = {
  validateTransactionInput,
  TYPES,
  INCOME_CATEGORIES,
  EXPENSE_CATEGORIES,
  ALL_CATEGORIES,
  PLATFORMS,
  PAYMENT_METHODS,
  MAX_AMOUNT,
  MAX_TITLE_LENGTH,
  MAX_NOTES_LENGTH,
};
