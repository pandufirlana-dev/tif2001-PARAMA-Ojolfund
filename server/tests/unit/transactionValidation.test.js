const { validateTransactionInput } = require('../../src/utils/transactionValidation');

const validIncome = {
  type: 'income',
  category: 'order',
  platform: 'gojek',
  amount: 50000,
  commission_percent: 20,
  payment_method: 'dompet',
  title: '  Tebet ke Senayan  ',
  notes: ' Termasuk tip ',
};

describe('validateTransactionInput', () => {
  test('F01 pemasukan valid → nilai bersih (teks di-trim)', () => {
    const { error, value } = validateTransactionInput(validIncome);
    expect(error).toBeUndefined();
    expect(value.title).toBe('Tebet ke Senayan');
    expect(value.notes).toBe('Termasuk tip');
    expect(value.platform).toBe('gojek');
    expect(value.commission_percent).toBe(20);
    expect(value.payment_method).toBe('dompet');
    expect(value.occurred_at).toBeNull();
  });

  test('pemasukan tanpa category memakai bawaan "order"', () => {
    const { value } = validateTransactionInput({ type: 'income', amount: 15000 });
    expect(value.category).toBe('order');
    expect(value.platform).toBeNull();
    expect(value.commission_percent).toBe(0);
    expect(value.payment_method).toBe('tunai');
  });

  test('pengeluaran valid → platform dan komisi diabaikan', () => {
    const { value } = validateTransactionInput({
      type: 'expense',
      category: 'bbm',
      amount: 30000,
      platform: 'grab',
      commission_percent: 50,
    });
    expect(value.platform).toBeNull();
    expect(value.commission_percent).toBe(0);
  });

  test('F02 type salah atau kosong → error', () => {
    expect(validateTransactionInput({ ...validIncome, type: 'lain' }).error).toMatch(/Type/);
    expect(validateTransactionInput({}).error).toMatch(/Type/);
    expect(validateTransactionInput(undefined).error).toMatch(/Type/);
  });

  test('F02 pengeluaran tanpa category → error', () => {
    expect(validateTransactionInput({ type: 'expense', amount: 5000 }).error).toMatch(/Category/);
  });

  test('category tidak cocok dengan type → error', () => {
    expect(validateTransactionInput({ ...validIncome, category: 'bbm' }).error).toMatch(/Category/);
    expect(
      validateTransactionInput({ type: 'expense', category: 'order', amount: 1000 }).error,
    ).toMatch(/Category/);
  });

  test('F02 amount bukan bilangan bulat positif → error', () => {
    expect(validateTransactionInput({ ...validIncome, amount: 0 }).error).toMatch(/Amount/);
    expect(validateTransactionInput({ ...validIncome, amount: 1.5 }).error).toMatch(/Amount/);
    expect(validateTransactionInput({ ...validIncome, amount: '50000' }).error).toMatch(/Amount/);
    expect(validateTransactionInput({ ...validIncome, amount: undefined }).error).toMatch(/Amount/);
    expect(validateTransactionInput({ ...validIncome, amount: 2000000000 }).error).toMatch(/Amount/);
  });

  test('payment_method di luar daftar → error', () => {
    expect(validateTransactionInput({ ...validIncome, payment_method: 'kripto' }).error).toMatch(
      /Payment_method/,
    );
  });

  test('platform tidak dikenal → error', () => {
    expect(validateTransactionInput({ ...validIncome, platform: 'bluebird' }).error).toMatch(
      /Platform/,
    );
  });

  test('commission_percent di luar 0-100 atau bukan angka → error', () => {
    expect(validateTransactionInput({ ...validIncome, commission_percent: 101 }).error).toMatch(
      /Commission/,
    );
    expect(validateTransactionInput({ ...validIncome, commission_percent: -1 }).error).toMatch(
      /Commission/,
    );
    expect(validateTransactionInput({ ...validIncome, commission_percent: '20' }).error).toMatch(
      /Commission/,
    );
  });

  test('title dan notes terlalu panjang atau bukan teks → error', () => {
    expect(validateTransactionInput({ ...validIncome, title: 'a'.repeat(151) }).error).toMatch(
      /Title/,
    );
    expect(validateTransactionInput({ ...validIncome, notes: 'a'.repeat(501) }).error).toMatch(
      /Notes/,
    );
    expect(validateTransactionInput({ ...validIncome, title: 123 }).error).toMatch(/Title/);
  });

  test('occurred_at tidak valid → error, valid → ISO string', () => {
    expect(validateTransactionInput({ ...validIncome, occurred_at: 'kemarin' }).error).toMatch(
      /Occurred_at/,
    );
    const { value } = validateTransactionInput({
      ...validIncome,
      occurred_at: '2026-11-26T08:00:00Z',
    });
    expect(value.occurred_at).toBe('2026-11-26T08:00:00.000Z');
  });
});

describe('shift_id (opsional)', () => {
  const base = { type: 'income', amount: 10000 };
  test('kosong → null, UUID valid diterima, selain itu ditolak', () => {
    expect(validateTransactionInput(base).value.shift_id).toBeNull();
    const id = '33333333-3333-4333-8333-333333333333';
    expect(validateTransactionInput({ ...base, shift_id: id }).value.shift_id).toBe(id);
    expect(validateTransactionInput({ ...base, shift_id: 'x' }).error).toBe('Shift_id bukan ID yang valid');
  });
});
