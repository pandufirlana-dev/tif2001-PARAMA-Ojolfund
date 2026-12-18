# OjolFund

**Buku kas harian untuk driver ojek online: catat pemasukan dan pengeluaran, lihat untung bersih per hari.**

[![Android Mobile CI](https://github.com/pandufirlana-dev/tif2001-PARAMA-Ojolfund/actions/workflows/mobile-ci.yml/badge.svg)](https://github.com/pandufirlana-dev/tif2001-PARAMA-Ojolfund/actions/workflows/mobile-ci.yml)
[![Server CI](https://github.com/pandufirlana-dev/tif2001-PARAMA-Ojolfund/actions/workflows/server-ci.yml/badge.svg)](https://github.com/pandufirlana-dev/tif2001-PARAMA-Ojolfund/actions/workflows/server-ci.yml)
[![CD](https://github.com/pandufirlana-dev/tif2001-PARAMA-Ojolfund/actions/workflows/cd.yml/badge.svg)](https://github.com/pandufirlana-dev/tif2001-PARAMA-Ojolfund/actions/workflows/cd.yml)

Proyek mata kuliah TIF2001 Software Development, Universitas Nusantara PGRI Kediri (Kelompok 1). Aplikasi Android (Kotlin, Jetpack Compose) dengan server REST API (Node.js, Express, PostgreSQL).

## Tautan produksi

| Apa | Tautan |
|---|---|
| Unduh aplikasi Android (APK) | [GitHub Releases](https://github.com/pandufirlana-dev/tif2001-PARAMA-Ojolfund/releases) |
| Server API produksi | `https://ojolfund-api.onrender.com/api/v1` |
| Pemeriksaan kesehatan server | [`/api/v1/health`](https://ojolfund-api.onrender.com/api/v1/health) |
| Papan tugas Sprint 1 | [GitHub Projects (Sprint 1)](https://github.com/users/pandufirlana-dev/projects/2) |
| Papan tugas Sprint 2 | [GitHub Projects (Sprint 2)](https://github.com/users/pandufirlana-dev/projects/7) |
| Panduan pengguna | [docs/user_guide.md](docs/user_guide.md) |

Aplikasi adalah aplikasi Android, bukan situs web, jadi tidak ada URL aplikasi yang dibuka di peramban. Server berjalan di paket gratis Render yang tidur setelah sekitar 15 menit tanpa trafik, sehingga permintaan pertama bisa memakan 30 sampai 60 detik.

## Pratinjau

| Riwayat transaksi | Catat transaksi | Ringkasan harian |
|:---:|:---:|:---:|
| <img src="docs/img/user_guide/02_transaksi_daftar.png" width="240" alt="Layar Riwayat Transaksi"> | <img src="docs/img/user_guide/03_form_catat.png" width="240" alt="Form Catat Transaksi"> | <img src="docs/img/user_guide/11_ringkasan_harian.png" width="240" alt="Layar Ringkasan Harian"> |

## Fitur

Sudah terhubung ke server produksi:

- Daftar dan masuk dengan email dan kata sandi (token JWT disimpan di DataStore).
- Catat, lihat, ubah, dan hapus transaksi pendapatan dan pengeluaran.
- Cari, filter jenis dan kategori, dan muat lebih banyak (paginasi).
- Foto struk (JPG, PNG, WebP, maksimal 2 MB) tersimpan di Supabase Storage.
- Ringkasan harian: kotor, komisi, operasional, untung bersih, dan kontribusi per platform.

Masih berupa pratinjau antarmuka dengan data contoh (belum ada tabel dan endpoint di server): Beranda, Shift, Kendaraan dan BBM, Target, Laporan, Komunitas, dan menu pengaturan di Profil. Login dengan Google dan nomor HP juga masih demo.

## Arsitektur

```mermaid
flowchart LR
    A[Aplikasi Android<br/>Kotlin + Compose] -- "HTTPS + JWT" --> B[Server Express<br/>Render]
    B --> C[(PostgreSQL)]
    B --> D[Supabase Storage<br/>foto struk]
    A -. "error" .-> S[Sentry]
    B -. "error" .-> S
    G[GitHub Actions] -- "build APK, tes, rilis" --> R[GitHub Releases]
    G -- "deploy hook" --> B
```

Alur unggah foto struk: aplikasi mengirim multipart ke server, server memvalidasi tipe dan ukuran lalu menyimpan berkas ke Supabase Storage, dan basis data hanya menyimpan URL publiknya. Rincian: [docs/cloud_setup.md](docs/cloud_setup.md).

### Layanan zero-cost

| Kebutuhan | Layanan (paket gratis) |
|---|---|
| Hosting server | Render (Web Service, Node) |
| Basis data | PostgreSQL |
| Penyimpanan foto | Supabase Storage (bucket `ojolfund-media`) |
| Pemantauan error | Sentry (proyek server dan Android) |
| CI/CD, artifact, rilis | GitHub Actions dan GitHub Releases |
| Tech stack klien | Kotlin, Jetpack Compose, Retrofit, OkHttp, DataStore, minSdk 24 |
| Tech stack server | Node.js 22, Express 5, pg, JWT, bcryptjs, Multer, Helmet, Jest |

## Tim dan kepemilikan modul

| Anggota | NPM | Peran | Direktori |
|---|---|---|---|
| M. Rafi Alfa Rizqi ([@mrafialfarizqi-dev](https://github.com/mrafialfarizqi-dev)) | 2413020010 | Mhs 1, Client / Mobile (Kotlin, Compose) | `mobile/`, `docs/mobile_*.md`, `docs/user_guide.md` |
| Marhandhy Waringga Jaddi ([@marhandhy-dev](https://github.com/marhandhy-dev)) | 2413020216 | Mhs 2, Backend dan basis data | `server/`, `docs/api_specifications.md`, `docs/database_schema.sql` |
| Pandu Firlana Putra ([@pandufirlana-dev](https://github.com/pandufirlana-dev)) | 2413020024 | Mhs 3, QA dan DevOps | `.github/`, `docs/ci_architecture.md`, `docs/test_matrix.md` |

## Menjalankan secara lokal

Prasyarat: Git, Node.js 22, PostgreSQL, JDK 17, dan Android Studio (emulator atau HP Android).

### Server

```bash
git clone https://github.com/pandufirlana-dev/tif2001-PARAMA-Ojolfund.git
cd tif2001-PARAMA-Ojolfund/server
npm ci
cp .env.example .env        # lalu isi DATABASE_URL dan JWT_SECRET (nilai contoh ada di berkas itu)
psql "$DATABASE_URL" -f ../docs/database_schema.sql   # membuat tabel users dan transactions
npm run dev                 # server di http://localhost:5000
curl http://localhost:5000/api/v1/health              # harus menjawab {"status":"ok",...}
```

Foto struk butuh `SUPABASE_URL` dan `SUPABASE_SERVICE_ROLE_KEY` (lihat [docs/cloud_setup.md](docs/cloud_setup.md)). Tanpa keduanya, fitur lain tetap berjalan. Jangan pernah meng-commit `server/.env`.

Tes dan lint server (tes memakai mock, tidak membutuhkan basis data):

```bash
npm run lint
npm test
```

### Aplikasi Android

1. Buka folder `mobile/` di Android Studio dan tunggu Gradle sync selesai.
2. Tambahkan alamat API ke `mobile/local.properties` (berkas ini tidak di-commit):
   ```properties
   # Emulator Android mengakses komputer lewat 10.0.2.2. Wajib berakhiran garis miring.
   api.base.url=http://10.0.2.2:5000/api/v1/
   # Atau pakai server produksi:
   # api.base.url=https://ojolfund-api.onrender.com/api/v1/
   ```
3. Jalankan dari Android Studio, atau lewat terminal:
   ```bash
   cd mobile
   ./gradlew assembleDebug                                  # APK: app/build/outputs/apk/debug/
   ./gradlew ktlintCheck testDebugUnitTest lintDebug        # kualitas kode dan tes
   ```

Daftar kunci konfigurasi dan secret: [docs/secrets_reference.md](docs/secrets_reference.md).

## Dokumentasi

| Dokumen | Isi |
|---|---|
| [docs/user_guide.md](docs/user_guide.md) | Panduan pengguna akhir dengan tangkapan layar |
| [docs/api_specifications.md](docs/api_specifications.md) | Kontrak REST API beserta contoh request dan response |
| [docs/database_schema.sql](docs/database_schema.sql) | DDL basis data |
| [docs/ci_architecture.md](docs/ci_architecture.md) | Arsitektur CI/CD |
| [docs/cloud_setup.md](docs/cloud_setup.md) | Penyimpanan media dan Sentry |
| [docs/security_audit_p14.md](docs/security_audit_p14.md) dan [SECURITY.md](SECURITY.md) | Audit keamanan |
| [CHANGELOG.md](CHANGELOG.md) | Catatan rilis |

## Lisensi

Lihat [LICENSE](LICENSE).
