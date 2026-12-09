// Verifikasi stabilitas koneksi database pada server produksi (P13).
// Pemakaian: BASE_URL=https://<host>/api/v1 REQUESTS=60 CONCURRENCY=10 node scripts/pool-check.js
// Menembak GET /health berulang dengan konkurensi tertentu, lalu melaporkan
// tingkat keberhasilan, latensi (p50/p95/max), dan snapshot pool terakhir.
const BASE = (process.env.BASE_URL || 'http://localhost:5000/api/v1').replace(/\/$/, '');
const TOTAL = Number(process.env.REQUESTS || 60);
const CONCURRENCY = Number(process.env.CONCURRENCY || 10);

const latencies = [];
let ok = 0;
let fail = 0;
let lastPool = null;
let sent = 0;

async function worker() {
  while (sent < TOTAL) {
    sent += 1;
    const t0 = Date.now();
    try {
      const res = await fetch(`${BASE}/health`);
      const data = await res.json().catch(() => ({}));
      if (res.status === 200 && data.database === 'connected') ok += 1;
      else fail += 1;
      if (data.pool) lastPool = data.pool;
    } catch {
      fail += 1;
    }
    latencies.push(Date.now() - t0);
  }
}

const pct = (arr, p) => arr[Math.min(arr.length - 1, Math.floor((p / 100) * arr.length))];

(async () => {
  console.info(`Target ${BASE}/health | ${TOTAL} request | konkurensi ${CONCURRENCY}`);
  console.info('Request pertama bisa lambat 30-50 detik (cold start Render free-tier).');
  const t0 = Date.now();
  await Promise.all(Array.from({ length: CONCURRENCY }, worker));
  latencies.sort((a, b) => a - b);
  console.info(`Selesai ${((Date.now() - t0) / 1000).toFixed(1)} detik`);
  console.info(`Sukses ${ok}/${TOTAL}, gagal ${fail}`);
  console.info(
    `Latensi ms: p50=${pct(latencies, 50)} p95=${pct(latencies, 95)} max=${latencies.at(-1)}`,
  );
  console.info('Pool terakhir:', JSON.stringify(lastPool));
  const waiting = lastPool?.waiting ?? 0;
  console.info(
    fail === 0 && waiting === 0 ? 'HASIL: pool stabil' : 'HASIL: ada masalah, periksa log Render',
  );
  process.exit(fail === 0 ? 0 : 1);
})();
