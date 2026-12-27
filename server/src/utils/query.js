const { isUuid } = require('./uuid');
const { TYPES, ALL_CATEGORIES, PLATFORMS } = require('./transactionValidation');

const DEFAULT_LIMIT = 10;
const MAX_LIMIT = 50;
const MAX_SEARCH_LENGTH = 100;

// Filter "category" menerima kategori transaksi ATAU kode platform, karena aplikasi mobile
// memakai satu chip filter (GoRide, GrabBike, Maxim, BBM, Parkir, ...).
const CATEGORY_FILTER_VALUES = [...new Set([...ALL_CATEGORIES, ...PLATFORMS])];

const parsePositiveInt = (raw, fallback) => {
  if (raw === undefined || raw === '') return fallback;
  if (typeof raw !== 'string' || !/^\d+$/.test(raw)) return null;
  const value = Number(raw);
  return value >= 1 ? value : null;
};

// ?page=2&limit=10 → { page, limit } atau { error }
const parsePagination = (query) => {
  const page = parsePositiveInt(query.page, 1);
  const limit = parsePositiveInt(query.limit, DEFAULT_LIMIT);
  if (page === null) return { error: 'Page harus bilangan bulat minimal 1' };
  if (limit === null || limit > MAX_LIMIT) {
    return { error: `Limit harus bilangan bulat 1 sampai ${MAX_LIMIT}` };
  }
  return { page, limit };
};

// Karakter khusus LIKE (% _ \) di-escape agar dianggap teks biasa.
const escapeLike = (text) => text.replace(/[\\%_]/g, '\\$&');

const isValidDate = (value) => {
  if (typeof value !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const parsed = new Date(`${value}T00:00:00Z`);
  return !Number.isNaN(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value;
};

// ?date_from=2026-11-01&date_to=2026-11-30 → { dateFrom, dateTo } atau { error }
const parseDateRange = (query) => {
  const result = { dateFrom: null, dateTo: null };
  const fields = [
    ['date_from', 'dateFrom'],
    ['date_to', 'dateTo'],
  ];
  for (const [key, field] of fields) {
    const raw = query[key];
    if (raw === undefined || raw === '') continue;
    if (!isValidDate(raw)) return { error: `${key} harus berformat YYYY-MM-DD yang valid` };
    result[field] = raw;
  }
  if (result.dateFrom && result.dateTo && result.dateFrom > result.dateTo) {
    return { error: 'date_from tidak boleh setelah date_to' };
  }
  return result;
};

const parseTransactionFilters = (query) => {
  const filters = {};
  const rules = [
    ['type', TYPES],
    ['category', CATEGORY_FILTER_VALUES],
    ['platform', PLATFORMS],
  ];
  for (const [key, allowed] of rules) {
    const raw = query[key];
    if (raw === undefined || raw === '') continue;
    if (typeof raw !== 'string' || !allowed.includes(raw)) {
      return { error: `Filter ${key} harus salah satu dari: ${allowed.join(', ')}` };
    }
    filters[key] = raw;
  }

  if (query.search !== undefined && query.search !== '') {
    if (typeof query.search !== 'string') return { error: 'Search harus berupa teks' };
    const search = query.search.trim();
    if (search.length > MAX_SEARCH_LENGTH) {
      return { error: `Search maksimal ${MAX_SEARCH_LENGTH} karakter` };
    }
    if (search) filters.search = search;
  }

  if (query.shift_id !== undefined && query.shift_id !== '') {
    if (!isUuid(query.shift_id)) return { error: 'Filter shift_id bukan ID yang valid' };
    filters.shiftId = query.shift_id;
  }

  const range = parseDateRange(query);
  if (range.error) return { error: range.error };
  if (range.dateFrom) filters.dateFrom = range.dateFrom;
  if (range.dateTo) filters.dateTo = range.dateTo;

  return { filters };
};

module.exports = {
  parsePagination,
  parseDateRange,
  parseTransactionFilters,
  escapeLike,
  DEFAULT_LIMIT,
  MAX_LIMIT,
};
