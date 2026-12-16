// Uji stabilitas koneksi database pool di server produksi lewat endpoint /health.
// Pemakaian:
//   BASE_URL=https://<host>/api/v1 REQUESTS=60 CONCURRENCY=10 node scripts/pool-check.js
// Lulus jika semua permintaan 200 dan database tetap "connected".
const BASE = (process.env.BASE_URL || 'http://localhost:5000/api/v1').replace(/\/$/, '');
const TOTAL = Number(process.env.REQUESTS) || 60;
const CONCURRENCY = Number(process.env.CONCURRENCY) || 10;

const results = [];
let sent = 0;

async function hit() {
  const started = performance.now();
  try {
    const res = await fetch(`${BASE}/health`);
    const body = await res.json().catch(() => null);
    results.push({
      status: res.status,
      database: body && body.database,
      ms: performance.now() - started,
      pool: body && body.pool,
    });
  } catch (err) {
    results.push({ status: 0, database: 'error', ms: performance.now() - started, error: err.message });
  }
}

async function worker() {
  while (sent < TOTAL) {
    sent += 1;
    await hit();
  }
}

function percentile(sorted, p) {
  return sorted[Math.min(sorted.length - 1, Math.floor((p / 100) * sorted.length))];
}

(async () => {
  console.info(`Target: ${BASE}/health, ${TOTAL} permintaan, ${CONCURRENCY} bersamaan`);

  // Permintaan pertama dipisah: server gratis bisa butuh 30-50 detik untuk bangun (cold start).
  const warmStart = performance.now();
  await hit();
  const warm = results.shift();
  console.info(`Pemanasan: status ${warm.status} dalam ${Math.round(performance.now() - warmStart)} ms`);

  sent = 1;
  const t0 = performance.now();
  await Promise.all(Array.from({ length: CONCURRENCY }, worker));
  const seconds = (performance.now() - t0) / 1000;

  const ok = results.filter((r) => r.status === 200 && r.database === 'connected').length;
  const times = results.map((r) => r.ms).sort((a, b) => a - b);
  const pools = results.map((r) => r.pool).filter(Boolean);
  const byStatus = results.reduce((acc, r) => ({ ...acc, [r.status]: (acc[r.status] || 0) + 1 }), {});

  console.info(`Selesai ${results.length} permintaan dalam ${seconds.toFixed(1)} detik`);
  console.info(`Status: ${JSON.stringify(byStatus)} | berhasil (200 + connected): ${ok}/${results.length}`);
  if (times.length > 0) {
    const avg = times.reduce((a, b) => a + b, 0) / times.length;
    console.info(
      `Latensi ms: min ${Math.round(times[0])}, rata-rata ${Math.round(avg)}, ` +
        `p95 ${Math.round(percentile(times, 95))}, maks ${Math.round(times[times.length - 1])}`,
    );
  }
  if (pools.length > 0) {
    console.info(
      `Pool: total maks ${Math.max(...pools.map((p) => p.total))}, ` +
        `menunggu maks ${Math.max(...pools.map((p) => p.waiting))}`,
    );
  } else {
    console.info('Pool: tidak ada data (health belum menampilkan statistik pool)');
  }

  const failed = results.length - ok;
  console.info(failed === 0 ? '\nHASIL: LULUS, koneksi stabil' : `\nHASIL: GAGAL, ${failed} permintaan bermasalah`);
  process.exit(failed === 0 ? 0 : 1);
})();
