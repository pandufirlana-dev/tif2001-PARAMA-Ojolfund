// E2E smoke test terhadap server yang sedang berjalan (lokal atau cloud).
// Pemakaian: BASE_URL=https://<host>/api/v1 node scripts/e2e-smoke.js
// Alur: health -> register -> login -> me -> transaksi (CRUD, pencarian, filter, paginasi).
// Langkah opsional (aktifkan dengan variabel lingkungan):
//   E2E_SUMMARY=1  ringkasan dasbor (butuh endpoint /transactions/summary dari tahap P12)
//   E2E_UPLOAD=1   unggah foto struk (butuh SUPABASE_URL dan SUPABASE_SERVICE_ROLE_KEY di server)
const BASE = (process.env.BASE_URL || 'http://localhost:5000/api/v1').replace(/\/$/, '');
const stamp = Date.now();
const user = {
  name: 'E2E Tester',
  email: `e2e_${stamp}@example.com`,
  password: 'Passw0rd!e2e',
};

async function call(method, path, body, token) {
  const res = await fetch(`${BASE}${path}`, {
    method,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const data = await res.json().catch(() => null);
  return { status: res.status, data };
}

let failed = 0;
function check(name, ok, extra = '') {
  console.info(`${ok ? 'PASS' : 'FAIL'}  ${name} ${extra}`);
  if (!ok) failed += 1;
}

(async () => {
  const health = await call('GET', '/health');
  check(
    'E2E-01 health + database terhubung',
    health.status === 200 && health.data?.database === 'connected',
    `(${health.status})`,
  );

  const reg = await call('POST', '/auth/register', user);
  check('E2E-02 register', reg.status === 201, `(${reg.status})`);

  const login = await call('POST', '/auth/login', { email: user.email, password: user.password });
  const token = login.data?.token;
  check(
    'E2E-03 login mengembalikan token',
    login.status === 200 && Boolean(token),
    `(${login.status})`,
  );

  const me = await call('GET', '/auth/me', null, token);
  check('E2E-04 /auth/me dengan token', me.status === 200, `(${me.status})`);

  const noToken = await call('GET', '/auth/me');
  check('E2E-05 /auth/me tanpa token ditolak', noToken.status === 401, `(${noToken.status})`);

  // ---- Sprint 2: transaksi ----
  const authHeader = { Authorization: `Bearer ${token}` };
  const noTokenTx = await call('GET', '/transactions');
  check('E2E-06 /transactions tanpa token ditolak', noTokenTx.status === 401, `(${noTokenTx.status})`);

  const title = `E2E order ${stamp}`;
  const created = await call(
    'POST',
    '/transactions',
    {
      type: 'income',
      platform: 'gojek',
      amount: 22500,
      commission_percent: 20,
      payment_method: 'dompet',
      title,
      notes: 'smoke test',
    },
    token,
  );
  const txId = created.data?.data?.id;
  check(
    'E2E-07 buat transaksi, komisi dan bersih dihitung server',
    created.status === 201 && created.data?.data?.net_amount === 18000 && Boolean(txId),
    `(${created.status})`,
  );

  const invalid = await call('POST', '/transactions', { type: 'income' }, token);
  check('E2E-08 data tidak valid ditolak', invalid.status === 400, `(${invalid.status})`);

  // Pencarian tidak peka huruf besar-kecil (ILIKE).
  const searchTerm = encodeURIComponent(`E2E ORDER ${stamp}`);
  const found = await call('GET', `/transactions?search=${searchTerm}&limit=5`, null, token);
  check(
    'E2E-09 pencarian ILIKE menemukan transaksi (tidak peka huruf besar-kecil)',
    found.status === 200 && found.data?.data?.some((item) => item.id === txId),
    `(${found.status})`,
  );

  const byCategory = await call('GET', `/transactions?category=gojek&search=${searchTerm}`, null, token);
  check(
    'E2E-10 filter category=gojek menemukan, category=bbm tidak',
    byCategory.status === 200 && byCategory.data?.data?.length === 1,
    `(${byCategory.status})`,
  );
  const wrongCategory = await call('GET', `/transactions?category=bbm&search=${searchTerm}`, null, token);
  check(
    'E2E-11 filter category=bbm tidak mengembalikan order ini',
    wrongCategory.status === 200 && wrongCategory.data?.data?.length === 0,
    `(${wrongCategory.status})`,
  );

  const page1 = await call('GET', '/transactions?page=1&limit=1', null, token);
  const pg = page1.data?.pagination;
  check(
    'E2E-12 metadata paginasi lengkap',
    page1.status === 200 &&
      pg?.currentPage === 1 &&
      pg?.limit === 1 &&
      Number.isInteger(pg?.totalRows) &&
      Number.isInteger(pg?.totalPages),
    `(${page1.status})`,
  );

  const beyond = await call('GET', '/transactions?page=99999&limit=10', null, token);
  check(
    'E2E-13 halaman melebihi total mengembalikan data kosong',
    beyond.status === 200 && Array.isArray(beyond.data?.data) && beyond.data.data.length === 0,
    `(${beyond.status})`,
  );

  const detail = await call('GET', `/transactions/${txId}`, null, token);
  check('E2E-14 detail transaksi', detail.status === 200 && detail.data?.data?.id === txId, `(${detail.status})`);

  const updated = await call(
    'PUT',
    `/transactions/${txId}`,
    { type: 'income', platform: 'gojek', amount: 30000, commission_percent: 20, title },
    token,
  );
  check(
    'E2E-15 ubah transaksi',
    updated.status === 200 && updated.data?.data?.amount === 30000,
    `(${updated.status})`,
  );

  if (process.env.E2E_SUMMARY === '1') {
    const summary = await call('GET', '/transactions/summary', null, token);
    check(
      'E2E-16 ringkasan hari ini memuat transaksi yang baru dibuat',
      summary.status === 200 &&
        summary.data?.data?.income_gross >= 30000 &&
        summary.data?.data?.income_count >= 1,
      `(${summary.status})`,
    );
  } else {
    console.info('SKIP  E2E-16 ringkasan (set E2E_SUMMARY=1 setelah tahap P12 aktif)');
  }

  if (process.env.E2E_UPLOAD === '1') {
    const upload = async (bytes, type, field = 'receipt') => {
      const form = new FormData();
      form.append(field, new Blob([bytes], { type }), 'struk.png');
      const res = await fetch(`${BASE}/transactions/${txId}/receipt`, {
        method: 'POST',
        headers: authHeader,
        body: form,
      });
      return { status: res.status, data: await res.json().catch(() => null) };
    };
    const PNG_1X1 = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4z8AAAAMBAQDJ/pLvAAAAAElFTkSuQmCC', 'base64');

    const okUpload = await upload(PNG_1X1, 'image/png');
    check(
      'E2E-17 unggah PNG valid, URL publik tersimpan',
      okUpload.status === 201 && String(okUpload.data?.data?.receipt_url).startsWith('http'),
      `(${okUpload.status})`,
    );

    const disguised = await upload(Buffer.from('<script>alert(1)</script>'), 'image/png');
    check('E2E-18 skrip bertipe image/png ditolak', disguised.status === 400, `(${disguised.status})`);

    const wrongType = await upload(Buffer.from('teks biasa'), 'text/plain');
    check('E2E-19 tipe text/plain ditolak', wrongType.status === 400, `(${wrongType.status})`);

    const tooBig = await upload(Buffer.concat([PNG_1X1, Buffer.alloc(2 * 1024 * 1024 + 4096)]), 'image/png');
    check('E2E-20 berkas lebih dari 2 MB ditolak', tooBig.status === 400, `(${tooBig.status})`);
  } else {
    console.info('SKIP  E2E-17..20 unggah struk (set E2E_UPLOAD=1 setelah Supabase Storage diatur)');
  }

  const removed = await call('DELETE', `/transactions/${txId}`, null, token);
  check('E2E-21 hapus transaksi', removed.status === 200, `(${removed.status})`);

  const gone = await call('GET', `/transactions/${txId}`, null, token);
  check('E2E-22 transaksi yang dihapus tidak ditemukan', gone.status === 404, `(${gone.status})`);

  console.info(failed === 0 ? '\nSemua langkah E2E lulus' : `\n${failed} langkah gagal`);
  process.exit(failed === 0 ? 0 : 1);
})().catch((err) => {
  console.error('E2E error:', err.message);
  process.exit(1);
});
