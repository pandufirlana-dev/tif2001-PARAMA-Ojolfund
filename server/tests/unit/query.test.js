const {
  parsePagination,
  parseDateRange,
  parseTransactionFilters,
  escapeLike,
} = require('../../src/utils/query');
const { detectImageType } = require('../../src/utils/imageType');

describe('parsePagination', () => {
  test('default page 1 dan limit 10', () => {
    expect(parsePagination({})).toEqual({ page: 1, limit: 10 });
  });

  test('F04 nilai valid dipakai', () => {
    expect(parsePagination({ page: '3', limit: '25' })).toEqual({ page: 3, limit: 25 });
  });

  test('page 0, negatif, atau bukan angka → error', () => {
    expect(parsePagination({ page: '0' }).error).toMatch(/Page/);
    expect(parsePagination({ page: '-1' }).error).toMatch(/Page/);
    expect(parsePagination({ page: 'abc' }).error).toMatch(/Page/);
  });

  test('limit di atas 50 atau 0 → error', () => {
    expect(parsePagination({ limit: '51' }).error).toMatch(/Limit/);
    expect(parsePagination({ limit: '0' }).error).toMatch(/Limit/);
  });
});

describe('escapeLike', () => {
  test('karakter khusus LIKE di-escape', () => {
    expect(escapeLike('50%_off')).toBe('50\\%\\_off');
    expect(escapeLike('a\\b')).toBe('a\\\\b');
  });

  test('teks biasa tidak berubah', () => {
    expect(escapeLike('bensin')).toBe('bensin');
  });
});

describe('parseDateRange', () => {
  test('tanpa parameter → keduanya null', () => {
    expect(parseDateRange({})).toEqual({ dateFrom: null, dateTo: null });
  });

  test('tanggal valid', () => {
    expect(parseDateRange({ date_from: '2026-11-01', date_to: '2026-11-30' })).toEqual({
      dateFrom: '2026-11-01',
      dateTo: '2026-11-30',
    });
  });

  test('format salah atau tanggal tidak ada → error', () => {
    expect(parseDateRange({ date_from: '01-11-2026' }).error).toMatch(/date_from/);
    expect(parseDateRange({ date_to: '2026-02-31' }).error).toMatch(/date_to/);
  });

  test('date_from setelah date_to → error', () => {
    expect(parseDateRange({ date_from: '2026-12-01', date_to: '2026-11-01' }).error).toMatch(
      /tidak boleh/,
    );
  });
});

describe('parseTransactionFilters', () => {
  test('F06 filter valid terkumpul', () => {
    const { filters } = parseTransactionFilters({
      type: 'expense',
      category: 'bbm',
      search: '  pertamax ',
      date_from: '2026-11-01',
    });
    expect(filters).toEqual({
      type: 'expense',
      category: 'bbm',
      search: 'pertamax',
      dateFrom: '2026-11-01',
    });
  });

  test('F06 category menerima kode platform (satu chip filter di aplikasi)', () => {
    expect(parseTransactionFilters({ category: 'gojek' }).filters.category).toBe('gojek');
    expect(parseTransactionFilters({ category: 'maxim' }).filters.category).toBe('maxim');
  });

  test('nilai di luar daftar → error', () => {
    expect(parseTransactionFilters({ type: 'lain' }).error).toMatch(/type/);
    expect(parseTransactionFilters({ category: 'rahasia' }).error).toMatch(/category/);
    expect(parseTransactionFilters({ platform: 'x' }).error).toMatch(/platform/);
  });

  test('search lebih dari 100 karakter atau berbentuk array → error', () => {
    expect(parseTransactionFilters({ search: 'a'.repeat(101) }).error).toMatch(/Search/);
    expect(parseTransactionFilters({ search: ['a', 'b'] }).error).toMatch(/Search/);
  });
});

describe('detectImageType', () => {
  test('mengenali JPEG, PNG, dan WebP dari byte awal', () => {
    expect(detectImageType(Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0, 0])).mime).toBe('image/jpeg');
    expect(
      detectImageType(Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0])).ext,
    ).toBe('png');
    expect(detectImageType(Buffer.from('RIFF1234WEBPVP8 ', 'ascii')).mime).toBe('image/webp');
  });

  test('F13 skrip atau GIF yang diberi nama .jpg ditolak', () => {
    expect(detectImageType(Buffer.from('<script>alert(1)</script>'))).toBeNull();
    expect(detectImageType(Buffer.from('GIF89a......'))).toBeNull();
  });

  test('bukan buffer atau buffer terlalu pendek → null', () => {
    expect(detectImageType('teks')).toBeNull();
    expect(detectImageType(Buffer.from([0xff]))).toBeNull();
  });
});
