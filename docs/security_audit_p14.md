# Audit Keamanan Pertemuan 14 (Fase 4)

Peran: DevOps & QA Specialist. Tanggal audit: 17 Desember 2026.

## 1. Fitur keamanan GitHub

| Fitur | Status |
|---|---|
| Dependency graph | Enabled |
| Dependabot alerts | Enabled |
| Dependabot security updates | Enabled |
| Secret scanning + Push protection | Enabled |

## 2. Dependabot (Security -> Dependabot)

| Alert | Paket | Severity | Status | PR |
|---|---|---|---|---|
| #6 | cross-spawn | Critical | Fixed | #110 |
| #8, #9 | cross-spawn | High | Fixed | #110 |
| #1 | body-parser | High | Fixed | #108 |
| #2 | qs | Moderate | Fixed | #111 |
| #11 | semver | Moderate | Fixed | #109 |
| #4 | glob | Moderate | Auto-dismissed | - |
| #3, #7 | minimatch | Moderate | Open (dev, transitive) | - |
| #5, #10 | glob | Moderate | Open (dev, transitive) | - |

Hasil: 0 alert Critical/High. Empat alert Moderate yang tersisa hanya berada
pada dependensi development (transitif) dan tidak ikut ke produksi.

## 3. Regresi dan CI

Server CI dan Android Mobile CI lulus (hijau) pada seluruh PR pembaruan
pustaka (#108 sampai #111) dan PR sesudahnya (#112 sampai #119).

## 4. Sentry

Filter `is:unresolved` kosong. Dua issue yang ada adalah event uji dari P12
(debug server dan debug klien) dan sudah ditandai Resolved.

## 5. Audit riwayat kredensial

Pemeriksaan seluruh riwayat commit untuk berkas `.env`, `*.jks`, `*.keystore`,
`google-services.json`, dan `local.properties` tidak menemukan satu pun berkas
tersebut.

## 6. Catatan

- Alert Moderate yang tersisa akan ditutup otomatis saat tersedia versi
  perbaikan dari pustaka induknya.
- Kredensial (DSN Sentry, JWT secret, kunci Supabase) hanya disimpan di
  GitHub Secrets dan environment Render, tidak pernah di repositori.
