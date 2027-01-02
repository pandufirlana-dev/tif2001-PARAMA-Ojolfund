# Changelog

Seluruh perubahan penting pada proyek OjolFund dicatat di berkas ini.
Format mengacu pada [Keep a Changelog](https://keepachangelog.com/id/1.1.0/) dan penomoran versi mengikuti [Semantic Versioning](https://semver.org/lang/id/).
Angka `#NN` adalah nomor Pull Request di GitHub.

## [Unreleased]

### Added
- Odometer akhir shift (`end_odometer_km`, dikirim saat `finish`) dan `distance_km` pada respons shift
- Unggah foto profil `POST /api/v1/auth/me/avatar` ke Supabase Storage
- `days_until_due` dan `remind_now` pada tagihan untuk pengingat H-3 di aplikasi
- Aturan sisih otomatis dana darurat didokumentasikan (dikerjakan aplikasi lewat `POST /savings`)

Rencana Sprint 2 ada di `docs/sprint1_review.md`.

## [1.0.0] - 2026-12-28

Rilis produksi perdana OjolFund: aplikasi Android terhubung ke API produksi di Render dan database PostgreSQL cloud.

### Added
- Modul CRUD transaksi di server (`/api/v1/transactions`) dengan pencarian, filter, paginasi, dan isolasi data per pengguna (#107)
- Unggah foto struk ke Supabase Storage dengan validasi tipe MIME (magic-byte) dan batas ukuran 2 MB (#107)
- Endpoint ringkasan `GET /api/v1/transactions/summary` berbasis agregasi data aktual (#116)
- Aplikasi mobile terhubung ke API untuk CRUD transaksi dan Ringkasan Harian (#115, #123)
- Backend produksi di Render (Singapore) dengan health check `/api/v1/health`
- Pemantauan galat real-time dengan Sentry di server dan Android (#82, #84)
- Dokumentasi final: README lengkap dan panduan pengguna dengan screenshot (#132)
- Otorisasi berbasis peran (RBAC): middleware `requireRole` dan endpoint admin `GET /api/v1/admin/users` (#142)
- Modul kendaraan, pengingat servis, dan catatan BBM; modul shift kerja dengan tautan `transactions.shift_id` (#146)
- Modul plan, amplop anggaran, tagihan, dan dana darurat (#146)
- Endpoint laporan `GET /api/v1/reports`; layar Laporan mobile terhubung ke API (#146, #147)
- ERD 10 tabel (`docs/database_schema.png`), DDL, dan kontrak API disinkronkan dengan skema produksi (#146)

### Changed
- Workflow CD meneruskan `API_BASE_URL` produksi ke build APK rilis (#112)
- APK artifact diterbitkan otomatis saat push ke `main` dengan URL API produksi (#124)
- Konfigurasi pool database diperkuat untuk stabilitas produksi (#117)
- SSL otomatis dimatikan untuk PostgreSQL localhost agar pengembangan lokal berjalan (#144)
- Perbaikan `best_day` pada laporan agar hanya menghitung hari berlaba positif (#148)

### Security & DevOps
- Hardening server: `helmet`, CORS dibatasi tanpa wildcard, rate limit endpoint auth, dan validasi input (#119)
- Remediasi kerentanan dependensi lewat Dependabot: `cross-spawn` (#110), `body-parser` (#108), `qs` (#111), `semver` (#109); tidak ada alert Critical/High tersisa
- Dependency graph, Dependabot alerts, security updates, Secret scanning, dan push protection diaktifkan; `.github/dependabot.yml` ditambahkan (#125)
- Kebijakan pelaporan celah (`SECURITY.md`) dan laporan audit `docs/security_audit_p14.md` (#125)
- Pengujian integrasi API transaksi dengan Supertest (#113)
- Perbaikan sesi dan UI klien (#118)
- Pipeline CI (lint dan unit test) serta CD (build APK, deploy backend, health check) via GitHub Actions

## [0.2.0] - 2026-12-03

Rilis tengah Sprint 2: pemantauan error dan pipeline rilis (CD).

### Added
- Sentry di klien Android dengan DSN dari `local.properties` (#82)
- Sentry di server (`@sentry/node`) dengan DSN dari environment variable, endpoint uji `/api/v1/debug-sentry`, dan skrip E2E smoke `server/scripts/e2e-smoke.js` (#84)
- Pencarian dengan debounce, paginasi, rekap dari data transaksi, serta pemilih foto struk dengan validasi tipe dan ukuran pada aplikasi mobile (#83)
- Workflow CD pada tag `v*.*.*`: build APK debug dan lampirkan pada GitHub Release (#60)

### Changed
- Pemegang hak cipta seluruh anggota kelompok dicantumkan pada `LICENSE` (#79)

### Fixed
- Nama berkas `authROUTES.js` diperbaiki menjadi `authRoutes.js` agar sesuai `require` dan berjalan di Linux/CI (#84)

## [0.1.0] - 2026-11-11

Rilis akhir Sprint 1 (Fondasi Sistem & Modul Autentikasi).

### Added

**Mobile (Android, Kotlin, Jetpack Compose)**
- Proyek Android dan komponen UI dasar: design tokens, komponen Compose yang dapat dipakai ulang, navigasi dan bottom bar (#19, #20)
- Layar welcome, login, OTP, home, transaksi, shift, kendaraan, profil, dan tambah pengeluaran (#20)
- `AuthViewModel` berbasis StateFlow dengan validasi form sisi klien (`AuthValidator`) (#20, #23)
- Layar login dan register email, klien Retrofit dengan `AuthInterceptor`, dan penyimpanan token JWT memakai DataStore (#23)
- Layar order, bahan bakar, ringkasan, laporan, target, dan komunitas beserta ViewModel-nya (#29)
- Splash screen, animasi transisi, pulsing dot, count-up, dan press scale (#36, #37)
- Logo launcher OjolFund (#41)
- Mode gelap dengan saklar tema, skeleton loading, haptic feedback, pull-to-refresh, dan onboarding pager (#42)
- Dokumentasi UI mobile (`docs/mobile_ui.md`) (#45)

**Server (Node.js, Express, PostgreSQL)**
- Server Express, koneksi pool PostgreSQL, dan skema tabel `users` (#11, #22)
- Endpoint `POST /api/v1/auth/register` dan `POST /api/v1/auth/login` dengan password bcrypt dan token JWT 24 jam (#22)
- Middleware `verifyToken` dan endpoint `GET /api/v1/auth/me` (#22)
- Spesifikasi API register dan login (`docs/api_specifications.md`) (#14)
- Konfigurasi ESLint dan Prettier (#27)

**DevOps dan QA**
- Template issue (bug, fitur) dan template Pull Request (#6)
- Template PR dengan bukti per area (mobile, backend, DevOps) dan `.github/REVIEW_CHECKLIST.md` untuk peer review (#21)
- Aturan `.gitignore` untuk Android (keystore, APK/AAB, `.idea`) (#21)
- Workflow `mobile-ci.yml`: Android Lint dan unit test pada setiap PR (#25)
- Workflow `server-ci.yml`: ESLint dan Jest pada setiap PR, serta artifact laporan tes (#33)
- Langkah `assembleDebug` dan artifact `app-debug-apk` pada `mobile-ci.yml` untuk verifikasi build APK debug
- Dokumentasi `docs/ci_architecture.md`, `docs/secrets_reference.md`, dan `docs/test_matrix.md` (#33)
- Branch protection pada `main`: wajib PR dengan approval dan status check hijau

**Pengujian**
- 31 unit test mobile: `AuthValidatorTest` (13), `AuthViewModelTest` (13), `AuthInterceptorTest` (4), dan `ExampleUnitTest` (1) dengan JUnit 4, MockK, dan kotlinx-coroutines-test (#31)
- 27 unit test server dengan Jest: controller auth, hashing bcrypt, token JWT, dan middleware `verifyToken` (#35)

### Changed
- Folder `client/` diganti nama menjadi `mobile/` (#20)
- Kode Kotlin diformat dengan ktlint (#23)
- Controller dan routes server disesuaikan dengan aturan ESLint; helper password dan token dipisah ke `utils/` (#27, #35)
- Workflow `mobile-ci.yml` tidak lagi memakai filter `paths` agar status check wajib selalu dilaporkan (#33)

### Fixed
- Isu Android Lint pada kode mobile (ContextCastToActivity dan ViewModelConstructorInComposable) (#28)
- `gradlew` dijadikan executable agar dapat dijalankan di runner CI (#25)
- Duplikasi blok Android dan judul yang rusak pada `.gitignore` dan `REVIEW_CHECKLIST.md` (#21)

### Known Issues
- Belum ada pengujian integrasi dengan database PostgreSQL sungguhan
- Code coverage belum diukur (JaCoCo belum dikonfigurasi)
- `ci.yml` dan `cd.yml` masih berupa placeholder (hanya `echo`)
- `ktlintCheck` belum dijalankan di CI
- `mobile/.env.example` masih memuat variabel sisa web (`VITE_API_BASE_URL`)

[Unreleased]: https://github.com/pandufirlana-dev/tif2001-PARAMA-Ojolfund/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/pandufirlana-dev/tif2001-PARAMA-Ojolfund/releases/tag/v1.0.0
[0.1.0]: https://github.com/pandufirlana-dev/tif2001-PARAMA-Ojolfund/releases/tag/v0.1.0
