// E2E smoke test terhadap server yang sedang berjalan (lokal atau cloud).
// Pemakaian: BASE_URL=https://<host>/api/v1 node scripts/e2e-smoke.js
// Alur: health -> register -> login -> me. Endpoint transaksi/dashboard ditambahkan setelah tersedia.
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

  console.info(failed === 0 ? '\nSemua langkah E2E lulus' : `\n${failed} langkah gagal`);
  process.exit(failed === 0 ? 0 : 1);
})().catch((err) => {
  console.error('E2E error:', err.message);
  process.exit(1);
});
