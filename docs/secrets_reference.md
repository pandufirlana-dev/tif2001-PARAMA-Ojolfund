# Secrets Reference

Dokumen ini mendaftar variabel rahasia yang dipakai proyek. **Jangan menuliskan nilai asli di berkas ini.**

## Variabel Lingkungan Server (`server/.env`, tidak di-commit)

Template: `server/.env.example`.

| Variabel | Dipakai oleh | Keterangan |
|---|---|---|
| `PORT` | `server/src/index.js` | Port HTTP server (contoh: 5000) |
| `DATABASE_URL` | `server/src/config/db.js` | Connection string PostgreSQL (Neon/Supabase), jangan tambahkan `?sslmode=require` (menyebabkan error self-signed certificate; SSL sudah diatur di `db.js`) |
| `JWT_SECRET` | `authController.js`, `verifyToken.js` | Kunci penandatangan JWT (masa berlaku token 24 jam) |
| `NODE_ENV` | server | `development` atau `production` |
| `SUPABASE_URL` | (rencana) modul upload media | URL proyek Supabase untuk Storage |
| `SUPABASE_SERVICE_ROLE_KEY` | (rencana) modul upload media | Kunci server untuk menulis ke bucket. **Hanya di server**, tidak boleh ada di aplikasi mobile |
| `SUPABASE_BUCKET` | (rencana) modul upload media | Nama bucket media (`ojolfund-media`) |
| `SENTRY_DSN` | `server/src/instrument.js` | DSN proyek Sentry `ojolfund-server`. Kosong = Sentry nonaktif |
| `ENABLE_SENTRY_TEST` | `server/src/index.js` | Opsional. `true` mengaktifkan `/api/v1/debug-sentry` di production (hanya saat uji) |

Aturan:
- `.env` dan `.env.*` diabaikan oleh `.gitignore`; hanya `.env.example` yang boleh di-commit dan hanya berisi placeholder.
- Jika sebuah secret pernah ter-commit, anggap bocor: ganti nilainya (rotate), lalu bersihkan dari riwayat.

## Konfigurasi Mobile

| Berkas | Catatan |
|---|---|
| `mobile/local.properties` | Path SDK lokal, diabaikan Git, tidak boleh di-commit |
| `mobile/local.properties` kunci `api.base.url` | Alamat API untuk build lokal, wajib berakhiran `/` (contoh produksi: `https://ojolfund-api.onrender.com/api/v1/`). Bukan rahasia, tetapi dibaca dari berkas lokal agar tidak tertulis di kode sumber |
| `mobile/app/src/main/res/xml/backup_rules.xml`, `data_extraction_rules.xml` | Mengecualikan `datastore/session.preferences_pb` (token JWT sesi) dari Auto Backup dan pemindahan perangkat |
| `*.jks`, `*.keystore` | Kunci penandatanganan aplikasi, diabaikan Git, tidak boleh di-commit |
| `mobile/.env.example` | Berisi `VITE_API_BASE_URL` (sisa template web); aplikasi Android tidak membaca variabel ini. Base URL API dikonfigurasi melalui konfigurasi build |

## Sentry Klien Android

| Sumber | Catatan |
|---|---|
| `mobile/local.properties` kunci `sentry.dsn` | DSN proyek `ojolfund-android` untuk build lokal, tidak di-commit |
| Env `SENTRY_DSN_ANDROID` | Dipakai build CI jika diperlukan |

## GitHub Secrets (Settings > Secrets and variables > Actions)

Saat ini workflow `mobile-ci.yml` dan `server-ci.yml` **tidak memerlukan** GitHub Secrets. Jika nanti ditambahkan (misalnya integration test dengan database atau CD), daftarkan di tabel ini:

| Nama secret | Dipakai oleh workflow | Keterangan | Status |
|---|---|---|---|
| `DATABASE_URL` | (rencana) server integration test | Database khusus pengujian, bukan database produksi | Belum dibuat |
| `JWT_SECRET` | (rencana) server integration test | Nilai acak khusus pengujian | Belum dibuat |
| `SENTRY_DSN` | (rencana) build dan deploy | DSN Sentry untuk server | Belum dibuat |
| `SENTRY_DSN` (Environment di Render) | runtime server cloud | Diisi di dasbor hosting, bukan di repo | Diisi saat Pertemuan 12 |
| `SENTRY_DSN_ANDROID` | (rencana) build mobile | DSN Sentry untuk aplikasi Android | Belum dibuat |
| `SUPABASE_URL`, `SUPABASE_BUCKET`, `SUPABASE_SERVICE_ROLE_KEY` | (rencana) job integration test | Gunakan proyek Supabase uji yang terpisah dari produksi; kunci `service_role` tidak boleh muncul di log | Belum dibuat |
| `RENDER_DEPLOY_HOOK` | `cd.yml` (job `Deploy Backend & Health Check`) | URL deploy hook layanan hosting backend | Belum dibuat |

Detail pembuatan akun dan kunci ada di `docs/cloud_setup.md`.

Aturan: nilai secret hanya diisi melalui halaman Settings GitHub, tidak pernah ditulis di berkas workflow atau dokumen.

## Variabel Repository (non-rahasia)

| Nama | Dipakai oleh | Keterangan |
|---|---|---|
| `ENABLE_BACKEND_DEPLOY` | `cd.yml` | `true` mengaktifkan job deploy backend; selain itu job dilewati |
| `BACKEND_HEALTH_URL` | `cd.yml` | URL `GET /health` backend setelah di-hosting |
| `API_BASE_URL` | `cd.yml` (langkah Build debug APK) | Alamat API produksi yang ditanam ke APK hasil CI, berakhiran `/`. Kosong berarti APK memakai alamat emulator `10.0.2.2` |

## Keputusan Least Privilege (service_role)

`SUPABASE_SERVICE_ROLE_KEY` melewati Row-Level Security. Risiko diterima dengan mitigasi: kunci hanya di server dan GitHub Secrets, endpoint upload dilindungi `verifyToken`, server memvalidasi tipe dan ukuran berkas (2 MB; jpeg/png/webp), dan CI memakai proyek uji. Alternatif lebih ketat (RLS berbasis JWT pengguna dan signed upload URL) dicatat untuk setelah Sprint 2.
