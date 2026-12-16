# Authentication Test Scenario Matrix

Matriks skenario uji modul autentikasi (Sprint 1). Jenis: **P** = positive, **N** = negative, **B** = boundary.
Status: **Diotomasi** = sudah ada test yang berjalan di CI; **Belum diotomasi** = belum ada test.

## A. Mobile - Validasi (`AuthValidatorTest`, 13 test)

| Fungsi | Skenario | Jenis | Status |
|---|---|---|---|
| validateEmail | kosong -> "wajib diisi" | N | Diotomasi |
| validateEmail | tanpa `@` -> format tidak valid | N | Diotomasi |
| validateEmail | tanpa suffix domain -> tidak valid | N | Diotomasi |
| validateEmail | valid dengan spasi di tepi (di-trim) | B | Diotomasi |
| validateName | kosong -> wajib diisi | N | Diotomasi |
| validateName | 1 karakter -> terlalu pendek | B | Diotomasi |
| validateName | nama valid | P | Diotomasi |
| validateLoginPassword | kosong -> wajib diisi | N | Diotomasi |
| validateLoginPassword | pendek tetap lolos (dicek backend) | B | Diotomasi |
| validateNewPassword | 7 karakter ditolak | B | Diotomasi |
| validateNewPassword | 8 karakter lolos | B | Diotomasi |
| validateConfirmPassword | tidak sama ditolak | N | Diotomasi |
| validateConfirmPassword | sama lolos | P | Diotomasi |

## B. Mobile - ViewModel (`AuthViewModelTest`, 13 test)

| Skenario | Jenis | Status |
|---|---|---|
| Login email format salah -> emailError | N | Diotomasi |
| Login password kosong -> passwordError | N | Diotomasi |
| Login sukses: Loading -> LoggedIn, token disimpan | P | Diotomasi |
| Login 401 -> pesan kredensial salah | N | Diotomasi |
| Login 401 tanpa body -> pesan default | N | Diotomasi |
| Login gagal jaringan -> pesan jaringan | N | Diotomasi |
| Mengetik setelah error -> status error dibersihkan | P | Diotomasi |
| consumeStatus: LoggedIn -> Idle | P | Diotomasi |
| Register password < 8 karakter ditolak | B | Diotomasi |
| Register konfirmasi tidak sama -> confirmError | N | Diotomasi |
| Register sukses -> Registered, email dipertahankan | P | Diotomasi |
| Register 409 -> email sudah terdaftar | N | Diotomasi |
| Logout -> token dihapus, form direset | P | Diotomasi |

## C. Mobile - Jaringan (`AuthInterceptorTest`, 4 test)

| Skenario | Jenis | Status |
|---|---|---|
| Header Bearer ditambahkan jika token ada | P | Diotomasi |
| Header tidak ditambahkan jika token null | N | Diotomasi |
| Header tidak ditambahkan jika token kosong | N | Diotomasi |
| Header Authorization yang sudah ada dipertahankan | B | Diotomasi |

## D. Backend - Jest (`server/tests/unit/`, 27 test)

Dijalankan oleh `server-ci.yml` melalui `npm test`. Database dan JWT di-mock, sehingga tidak membutuhkan PostgreSQL.

| Berkas | Skenario | Jumlah | Status |
|---|---|---|---|
| `authController.test.js` (register) | field kosong 400; format email salah 400; password < 8 karakter 400; sukses 201 dengan password ter-hash; email duplikat (23505) 409; error DB 500 | 6 | Diotomasi |
| `authController.test.js` (login) | field kosong 400; email tidak terdaftar 401; password salah 401 (pesan sama); sukses 200 dengan token tanpa field password; error DB 500 | 5 | Diotomasi |
| `password.test.js` (bcrypt) | hash berbeda dari password asli; format bcrypt cost 10; salt acak; comparePassword benar dan salah; menolak input non-string | 6 | Diotomasi |
| `token.test.js` (JWT) | format 3 bagian; payload id dan role; tanpa password; masa berlaku 24 jam; secret salah ditolak | 5 | Diotomasi |
| `verifyToken.test.js` | tanpa header 401; tanpa prefix Bearer 401; token tidak valid 401; token kedaluwarsa 401; token valid memanggil next() | 5 | Diotomasi |

Belum tercakup: pengujian integrasi endpoint ke database PostgreSQL sungguhan (rencana Sprint 2).

## E. Mobile - CRUD Transaksi (`LedgerViewModelTest`, 11 test)

Menguji logika CRUD transaksi di sisi klien (data masih tersimpan di memori ViewModel).

| Skenario | Jenis | Status |
|---|---|---|
| Pengeluaran disimpan bernilai negatif dan tampil paling atas | P | Diotomasi |
| Pemasukan disimpan bernilai positif | P | Diotomasi |
| Judul kosong memakai label kategori | B | Diotomasi |
| Transaksi baru mendapat ID unik | P | Diotomasi |
| Update hanya mengubah transaksi yang dituju | P | Diotomasi |
| Update mempertahankan tag jika kategori tidak berubah | B | Diotomasi |
| Update dapat mengubah pengeluaran menjadi pemasukan | P | Diotomasi |
| Update dengan ID tidak dikenal tidak mengubah apa pun | N | Diotomasi |
| Hapus hanya menghapus transaksi yang dituju | P | Diotomasi |
| Hapus dengan ID tidak dikenal tidak mengubah apa pun | N | Diotomasi |
| Konversi ke draft menjaga nominal positif dan arah transaksi | B | Diotomasi |

Belum tercakup: pencarian kata kunci dan filter kategori pada layar transaksi.

## F. Backend - CRUD (rencana)

Endpoint CRUD backend belum ada di `main`. Skenario berikut adalah **usulan** dan disesuaikan dengan kontrak API dari Mhs 2 (`docs/api_specifications.md`) setelah endpoint tersedia.

| ID | Skenario | Respons diharapkan | Jenis | Status |
|---|---|---|---|---|
| F01 | Buat data dengan field valid | 201 dan data tersimpan | P | Diotomasi (tes integrasi, butuh TEST_DATABASE_URL) |
| F02 | Buat data dengan field wajib kosong | 400 | N | Diotomasi (tes integrasi, butuh TEST_DATABASE_URL) |
| F03 | Buat data tanpa token | 401 | N | Diotomasi (tes integrasi, butuh TEST_DATABASE_URL) |
| F04 | Daftar data dengan `page` dan `limit` | 200 dengan metadata `totalRows`, `totalPages`, `currentPage` | P | Diotomasi (tes integrasi, butuh TEST_DATABASE_URL) |
| F05 | Pencarian `search` (tidak membedakan huruf besar/kecil) | hanya data yang cocok | P | Diotomasi (tes integrasi, butuh TEST_DATABASE_URL) |
| F06 | Filter `category` | hanya data kategori tersebut | P | Diotomasi (tes integrasi, butuh TEST_DATABASE_URL) |
| F07 | `page` melebihi total halaman | 200 dengan daftar kosong | B | Diotomasi (tes integrasi, butuh TEST_DATABASE_URL) |
| F08 | Ubah data milik sendiri | 200 | P | Diotomasi (tes integrasi, butuh TEST_DATABASE_URL) |
| F09 | Ubah data dengan ID tidak ada | 404 | N | Diotomasi (tes integrasi, butuh TEST_DATABASE_URL) |
| F10 | Hapus data | 200 atau 204, data hilang dari daftar | P | Diotomasi (tes integrasi, butuh TEST_DATABASE_URL) |
| F11 | Unggah gambar valid (JPEG/PNG/WebP, maksimal 2 MB) | 201 dengan URL publik | P | Diotomasi (tes integrasi, butuh TEST_DATABASE_URL) |
| F12 | Unggah gambar lebih dari 2 MB | 400 atau 413 | B | Diotomasi (tes integrasi, butuh TEST_DATABASE_URL) |
| F13 | Unggah berkas bertipe tidak diizinkan | 400 | N | Diotomasi (tes integrasi, butuh TEST_DATABASE_URL) |

## Ringkasan

| Area | Test otomatis |
|---|---|
| A. AuthValidator | 13 |
| B. AuthViewModel | 13 |
| C. AuthInterceptor | 4 |
| E. LedgerViewModel (CRUD transaksi) | 11 |
| Bawaan (`ExampleUnitTest`) | 1 |
| **Total mobile (`testDebugUnitTest`)** | **42** |
| D. Backend auth (Jest) | 27 |
| **Total keseluruhan** | **69** |
| Catatan riwayat | Total 58 tes pada penutupan Sprint 1 (PR #44: 31 mobile + 27 backend); 11 tes `LedgerViewModelTest` ditambahkan pada PR #52 sehingga total 69 |
| F. Backend CRUD | 0 dari 13 skenario (menunggu endpoint) |

## Code Coverage

Belum diukur. Perlu JaCoCo (mobile) dan `npm run test:coverage` (server, sudah tersedia). Isi persentase setelah dijalankan.

## Pengujian E2E dan Pemantauan (Pertemuan 12)

Skrip: `server/scripts/e2e-smoke.js` (`BASE_URL=<url>/api/v1 node scripts/e2e-smoke.js`).

| ID | Langkah | Hasil diharapkan | Status |
|---|---|---|---|
| E2E-01 | `GET /health` | 200, `database: connected` | Otomatis |
| E2E-02 | `POST /auth/register` | 201 | Otomatis |
| E2E-03 | `POST /auth/login` | 200 + token | Otomatis |
| E2E-04 | `GET /auth/me` dengan token | 200 | Otomatis |
| E2E-05 | `GET /auth/me` tanpa token | 401 | Otomatis |
| E2E-06 | Buat transaksi lalu tampil di dasbor | Data riil dari DB | Menunggu endpoint transaksi/dasbor |
| MON-01 | `GET /api/v1/debug-sentry` | 500 + event muncul di proyek `ojolfund-server` | Manual |
| MON-02 | Build debug Android dengan `sentry.dsn` | Event muncul di proyek `ojolfund-android` | Manual |
