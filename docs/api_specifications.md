# Spesifikasi API: Modul Autentikasi (Sprint 1)

Base URL (development): `http://localhost:5000/api/v1`

| Lingkungan                                         | Base URL                        |
| -------------------------------------------------- | ------------------------------- |
| Emulator Android                                   | `http://10.0.2.2:5000/api/v1/`  |
| HP fisik via USB (`adb reverse tcp:5000 tcp:5000`) | `http://localhost:5000/api/v1/` |

Semua request dan respons berformat JSON (`Content-Type: application/json`).

## 1. Register

`POST /auth/register`

**Request body**

```json
{
  "name": "Tester",
  "email": "tester@example.com",
  "password": "Password123"
}
```

| Field    | Tipe   | Wajib | Aturan                                                |
| -------- | ------ | ----- | ----------------------------------------------------- |
| name     | string | Ya    | Tidak boleh kosong, maksimal 100 karakter             |
| email    | string | Ya    | Format email valid, harus unik, maksimal 150 karakter |
| password | string | Ya    | 8 sampai 72 karakter (batas bcrypt)                   |

Semua field harus bertipe teks (string).

**Respons sukses: 201 Created**

```json
{
  "message": "Registrasi berhasil",
  "user": {
    "id": "uuid",
    "name": "Tester",
    "email": "tester@example.com",
    "role": "user",
    "created_at": "2026-11-04T08:00:00.000Z"
  }
}
```

**Respons galat**

| Status | Kondisi                                                | Body                                                                       |
| ------ | ------------------------------------------------------ | -------------------------------------------------------------------------- |
| 400    | Ada field kosong                                       | `{ "message": "Name, email, dan password wajib diisi" }`                   |
| 400    | Field bukan teks                                       | `{ "message": "Name, email, dan password harus berupa teks" }`             |
| 400    | Name lebih dari 100 atau email lebih dari 150 karakter | `{ "message": "Name maksimal 100 dan email maksimal 150 karakter" }`       |
| 400    | Password lebih dari 72 karakter                        | `{ "message": "Password maksimal 72 karakter" }`                           |
| 400    | Format email tidak valid                               | `{ "message": "Format email tidak valid" }`                                |
| 400    | Password kurang dari 8 karakter                        | `{ "message": "Password minimal 8 karakter" }`                             |
| 409    | Email sudah terdaftar                                  | `{ "message": "Email sudah terdaftar" }`                                   |
| 429    | Terlalu banyak percobaan (lihat bagian 4a)             | `{ "message": "Terlalu banyak percobaan, coba lagi beberapa menit lagi" }` |
| 500    | Kesalahan server                                       | `{ "message": "Terjadi kesalahan pada server" }`                           |

## 2. Login

`POST /auth/login`

**Request body**

```json
{
  "email": "tester@example.com",
  "password": "Password123"
}
```

**Respons sukses: 200 OK**

```json
{
  "message": "Login berhasil",
  "token": "<JWT>",
  "user": {
    "id": "uuid",
    "name": "Tester",
    "email": "tester@example.com",
    "role": "user"
  }
}
```

**Respons galat**

| Status | Kondisi                                    | Body                                                                       |
| ------ | ------------------------------------------ | -------------------------------------------------------------------------- |
| 400    | Email atau password kosong                 | `{ "message": "Email dan password wajib diisi" }`                          |
| 400    | Email atau password bukan teks             | `{ "message": "Email dan password harus berupa teks" }`                    |
| 401    | Email tidak terdaftar atau password salah  | `{ "message": "Email atau kata sandi salah" }`                             |
| 429    | Terlalu banyak percobaan (lihat bagian 4a) | `{ "message": "Terlalu banyak percobaan, coba lagi beberapa menit lagi" }` |
| 500    | Kesalahan server                           | `{ "message": "Terjadi kesalahan pada server" }`                           |

Pesan 401 sengaja dibuat sama untuk email tidak terdaftar dan password salah, agar tidak membocorkan email mana yang terdaftar.

## 3. Health check

`GET /health`

| Status | Body                                                                                           |
| ------ | ---------------------------------------------------------------------------------------------- |
| 200    | `{ "status": "ok", "database": "connected", "pool": { "total": 1, "idle": 1, "waiting": 0 } }` |
| 500    | `{ "status": "error", "database": "disconnected" }`                                            |

## 3a. Cek token: `GET /auth/me`

Butuh header `Authorization: Bearer <token>`.

**Respons sukses: 200 OK**

```json
{
  "message": "Token valid",
  "user": { "id": "uuid", "role": "user", "iat": 1766000000, "exp": 1766086400 }
}
```

Galat: `401` dengan pesan `Token tidak ditemukan` atau `Token tidak valid` (lihat bagian 4).

> `GET /debug-sentry` hanya ada di luar production dan sengaja tidak menjadi bagian kontrak.

## 4. Token JWT

- Algoritma HS256 (dikunci di server), ditandatangani dengan `JWT_SECRET`.
- Masa berlaku: **24 jam**.
- Payload: `{ "id": "<uuid user>", "role": "<role>" }`.
- Dikirim klien pada endpoint terproteksi lewat header:

```
Authorization: Bearer <token>
```

Respons middleware `verifyToken` (untuk endpoint terproteksi pada sprint berikutnya):

| Status | Kondisi                                                       | Body                                     |
| ------ | ------------------------------------------------------------- | ---------------------------------------- |
| 401    | Header Authorization tidak ada atau tidak berawalan `Bearer ` | `{ "message": "Token tidak ditemukan" }` |
| 401    | Token tidak valid atau kedaluwarsa                            | `{ "message": "Token tidak valid" }`     |

## 4a. Batas laju dan keamanan header

- `/auth/*` dibatasi **30 permintaan per 15 menit per IP**. Kelebihannya dijawab `429` dengan body `{ "message": "Terlalu banyak percobaan, coba lagi beberapa menit lagi" }`. Header `RateLimit` standar ikut dikirim.
- Seluruh respons membawa header keamanan `helmet`, dan `X-Powered-By` dinonaktifkan.
- CORS hanya mengizinkan origin di variabel `CORS_ORIGINS`. Di produksi tanpa nilai itu, semua origin web ditolak. Aplikasi Android tidak terpengaruh.
- Body JSON maksimal 100 KB (`413` bila lebih) dan JSON rusak dijawab `400` dengan `{ "message": "Body JSON tidak valid" }`.

## 5. Catatan untuk klien mobile

- `baseUrl` Retrofit harus diakhiri `/`, dan path endpoint tidak diawali `/` (misalnya `auth/login`).
- Nama field request dan respons harus sama persis dengan dokumen ini (huruf besar-kecil dihitung).
- Simpan token di DataStore atau EncryptedSharedPreferences, bukan teks polos.
- Pada development memakai `http`, Android butuh `usesCleartextTraffic` atau network security config.

---

# Spesifikasi API: Modul Transaksi (Sprint 2)

Base URL produksi: `https://<nama-service>.onrender.com/api/v1/` (isi dengan alamat Render tim).
Semua endpoint di bagian ini **wajib** memakai header `Authorization: Bearer <token>` dari `POST /auth/login`.
Format galat tetap `{ "message": "..." }`.

> Server gratis di Render tidur setelah 15 menit tanpa trafik. Permintaan pertama bisa 30 sampai 50 detik,
> jadi klien wajib menampilkan indikator loading.

## 6. Model Transaction

| Field              | Tipe          | Keterangan                                                                                                             |
| ------------------ | ------------- | ---------------------------------------------------------------------------------------------------------------------- |
| id                 | string (UUID) | Dibuat server                                                                                                          |
| type               | string        | `income` (pemasukan) atau `expense` (pengeluaran)                                                                      |
| category           | string        | income: `order`, `tip`, `bonus` (bawaan `order`). expense: `bbm`, `parkir`, `makan`, `paket_data`, `servis`, `lainnya` |
| platform           | string / null | Hanya income: `gojek`, `grab`, `maxim`, `lainnya`                                                                      |
| amount             | integer       | Rupiah, bilangan bulat positif, maksimal 1.000.000.000. Income = tarif kotor, expense = biaya                          |
| commission_percent | number        | Hanya income, 0 sampai 100 (bawaan 0). Expense selalu 0                                                                |
| commission_amount  | integer       | **Dihitung server**: pembulatan `amount x commission_percent / 100`                                                    |
| net_amount         | integer       | **Dihitung server**: `amount - commission_amount`                                                                      |
| signed_amount      | integer       | **Dihitung server**: income = `net_amount` (positif), expense = `-amount`. Siap tampil di daftar                       |
| payment_method     | string        | `tunai` (bawaan), `dompet`, `qris`, `debit`                                                                            |
| title              | string / null | Judul, maksimal 150 karakter (misal rute `Tebet ke Senayan`, atau `Pertalite 2,5 L SPBU 34`)                           |
| notes              | string / null | Catatan, maksimal 500 karakter                                                                                         |
| receipt_url        | string / null | URL foto struk di cloud storage (lihat bagian 10)                                                                      |
| occurred_at        | string (ISO)  | Waktu kejadian (bawaan: saat dibuat)                                                                                   |
| created_at         | string (ISO)  | Dibuat server                                                                                                          |
| updated_at         | string (ISO)  | Dibuat server                                                                                                          |

Field tambahan yang dikirim klien dan tidak dikenal akan diabaikan.

## 7. Konvensi galat

| Status | Pesan                                         | Kondisi                                                               |
| ------ | --------------------------------------------- | --------------------------------------------------------------------- |
| 400    | `ID tidak valid`                              | `:id` bukan UUID                                                      |
| 400    | sesuai aturan validasi                        | Input tidak lolos (contoh: `Amount harus bilangan bulat positif ...`) |
| 401    | `Token tidak ditemukan` / `Token tidak valid` | Dari middleware `verifyToken`                                         |
| 401    | `Akun tidak ditemukan, silakan login ulang`   | Token valid tetapi akunnya sudah dihapus                              |
| 404    | `Data tidak ditemukan`                        | Tidak ada, atau milik user lain (data user lain tidak pernah bocor)   |
| 500    | `Terjadi kesalahan pada server`               | Kesalahan server                                                      |

## 8. Daftar: `GET /transactions`

Pencarian, penyaringan, dan paginasi diproses di server (`ILIKE`, `LIMIT`, `OFFSET`). Semua parameter opsional.

| Parameter | Contoh       | Keterangan                                                                                                                         |
| --------- | ------------ | ---------------------------------------------------------------------------------------------------------------------------------- |
| search    | `goride`     | Tidak peka huruf besar-kecil. Mencari di title, notes, category, platform, dan nama platform di aplikasi (GoRide, GrabBike, Maxim) |
| type      | `expense`    | `income` atau `expense`                                                                                                            |
| category  | `bbm`        | Kategori **atau** kode platform (`gojek`, `grab`, `maxim`, `lainnya`), sesuai chip filter di aplikasi                              |
| platform  | `gojek`      | Hanya kode platform                                                                                                                |
| date_from | `2026-12-01` | `YYYY-MM-DD`, zona waktu WIB                                                                                                       |
| date_to   | `2026-12-09` | `YYYY-MM-DD`, zona waktu WIB                                                                                                       |
| page      | `2`          | Bawaan 1                                                                                                                           |
| limit     | `5`          | Bawaan 10, maksimal 50                                                                                                             |

Urutan: terbaru dulu (`occurred_at` menurun). Offset = (page - 1) x limit.

**200 OK**

```json
{
  "data": [
    {
      "id": "6f1c2b1e-0000-4000-8000-000000000001",
      "type": "income",
      "category": "order",
      "platform": "gojek",
      "amount": 22500,
      "commission_percent": 20,
      "commission_amount": 4500,
      "net_amount": 18000,
      "signed_amount": 18000,
      "payment_method": "dompet",
      "title": "Tebet ke Senayan",
      "notes": "Termasuk tip",
      "receipt_url": null,
      "occurred_at": "2026-12-09T04:42:00.000Z",
      "created_at": "2026-12-09T04:42:00.000Z",
      "updated_at": "2026-12-09T04:42:00.000Z"
    }
  ],
  "pagination": {
    "currentPage": 1,
    "limit": 10,
    "totalRows": 25,
    "totalPages": 3
  }
}
```

`page` melebihi `totalPages` menghasilkan **200** dengan `data` kosong. Parameter tidak valid menghasilkan **400**.

## 9. Detail, tambah, ubah, hapus

### `GET /transactions/:id`

**200 OK** `{ "data": { ...transaction } }`. Galat: 400, 404.

### `POST /transactions`

```json
{
  "type": "income",
  "platform": "gojek",
  "amount": 22500,
  "commission_percent": 20,
  "payment_method": "dompet",
  "title": "Tebet ke Senayan",
  "notes": "Termasuk tip"
}
```

Wajib: `type` dan `amount`. Pengeluaran juga wajib `category`. Pemasukan tanpa `category` memakai `order`.

**201 Created** `{ "message": "Data berhasil ditambahkan", "data": { ...transaction } }`. Galat: 400, 401.

### `PUT /transactions/:id`

Body sama dengan tambah (kirim semua field). `receipt_url` tidak berubah.

**200 OK** `{ "message": "Data berhasil diperbarui", "data": { ...transaction } }`. Galat: 400, 404.

### `DELETE /transactions/:id`

**200 OK** `{ "message": "Data berhasil dihapus" }`. Foto struk di cloud ikut dihapus. Galat: 400, 404.

## 10. Unggah foto struk: `POST /transactions/:id/receipt`

`Content-Type: multipart/form-data`, satu berkas pada field bernama **`receipt`**.

Aturan: maksimal **2 MB**, hanya `image/jpeg`, `image/png`, `image/webp`. Server memeriksa tipe MIME **dan** isi berkas
(byte awal), sehingga skrip yang hanya diganti namanya menjadi `.jpg` ditolak. Berkas ditampung sementara di memori,
dikirim ke Supabase Storage (bucket `ojolfund-media`), dan database hanya menyimpan URL publiknya.
Mengunggah ulang menggantikan foto lama.

**201 Created** `{ "message": "Struk berhasil diunggah", "data": { ...transaction, "receipt_url": "https://..." } }`

| Status | Pesan                                                     |
| ------ | --------------------------------------------------------- |
| 400    | `Ukuran berkas maksimal 2 MB`                             |
| 400    | `Tipe berkas harus JPEG, PNG, atau WebP`                  |
| 400    | `Isi berkas bukan gambar JPEG, PNG, atau WebP yang valid` |
| 400    | `Berkas "receipt" wajib diunggah`                         |
| 400    | `Nama field berkas harus "receipt"`                       |
| 404    | `Data tidak ditemukan`                                    |
| 500    | `Gagal mengunggah berkas ke penyimpanan cloud`            |

## 11. Pemetaan ke model aplikasi mobile

| Aplikasi (`Transaction` / `TransactionDraft`)          | API                                                                     |
| ------------------------------------------------------ | ----------------------------------------------------------------------- |
| `id: Int`                                              | `id` berupa UUID (String), tipe di aplikasi perlu diubah                |
| `amount: Long` (bersih, bertanda)                      | `signed_amount`                                                         |
| `title`                                                | `title`                                                                 |
| `subtitle` (catatan)                                   | `notes`                                                                 |
| `method` (`Tunai`, `Dompet`, `QRIS`)                   | `payment_method` (`tunai`, `dompet`, `qris`)                            |
| `tagKind` GORIDE / GRAB / MAXIM / LAINNYA (pemasukan)  | `platform` = `gojek` / `grab` / `maxim` / `lainnya`, `type` = `income`  |
| `tagKind` BBM / PARKIR / MAKAN / LAINNYA (pengeluaran) | `category` = `bbm` / `parkir` / `makan` / `lainnya`, `type` = `expense` |
| `ExpenseCategory` DATA / SERVIS                        | `category` = `paket_data` / `servis`                                    |
| komisi (persen bulat di form order)                    | `commission_percent`                                                    |
| `tag` ("GoRide #1084") dan `time`, `group`             | Dibuat di aplikasi dari `platform` dan `occurred_at`                    |
| `TransactionQuery.search` / `.category`                | `search` / `category`                                                   |

## 12. Ringkasan dasbor: `GET /transactions/summary`

Semua angka dihitung dari database (`SUM` dan `COUNT`), bukan data statis. Tanggal mengikuti zona waktu WIB.

| Parameter | Contoh       | Keterangan                                                                  |
| --------- | ------------ | --------------------------------------------------------------------------- |
| date_from | `2026-12-01` | `YYYY-MM-DD`. Tanpa parameter sama sekali, ringkasan untuk **hari ini WIB** |
| date_to   | `2026-12-09` | `YYYY-MM-DD`. Jika hanya `date_from` diisi, ringkasan untuk satu hari itu   |

**200 OK**

```json
{
  "data": {
    "period": { "date_from": null, "date_to": null },
    "income_gross": 165000,
    "commission_total": 25000,
    "income_net": 140000,
    "expense_total": 30000,
    "profit": 110000,
    "income_count": 6,
    "expense_count": 2,
    "fuel_cost": 25000,
    "parking_cost": 5000,
    "by_platform": [
      {
        "platform": "gojek",
        "name": "GoRide",
        "trips": 3,
        "gross": 95000,
        "net": 72000,
        "share_percent": 57.6
      },
      {
        "platform": "grab",
        "name": "GrabBike",
        "trips": 2,
        "gross": 51000,
        "net": 38000,
        "share_percent": 30.4
      }
    ],
    "by_category": [
      { "type": "income", "category": "order", "count": 6, "total": 165000 },
      { "type": "expense", "category": "bbm", "count": 1, "total": 25000 }
    ]
  }
}
```

Rumus: `income_net = income_gross - commission_total`, `profit = income_net - expense_total`.
`share_percent` adalah porsi pendapatan bersih platform terhadap total bersih seluruh platform.
Galat: 400 (`date_from` atau `date_to` tidak valid), 401, 500.

Belum tersedia di API ini (membutuhkan tabel shift dan kendaraan di tahap berikutnya): order batal, durasi on-bid,
jarak tempuh, dan efisiensi km per liter.

## 13. Khusus admin: `GET /admin/users`

Daftar maksimal 100 pengguna terbaru, tanpa kolom `password`. Butuh header `Authorization: Bearer <token>` dengan `role` = `admin` (peran dibaca dari token).

**Respons sukses: 200 OK**

```json
{
  "data": [
    {
      "id": "uuid",
      "name": "Tester",
      "email": "tester@example.com",
      "role": "user",
      "created_at": "2026-12-01T08:00:00.000Z"
    }
  ]
}
```

| Status | Kondisi                       | Body                                                              |
| ------ | ----------------------------- | ----------------------------------------------------------------- |
| 401    | Token tidak ada / tidak valid | `{ "message": "Token tidak ditemukan" }` atau `Token tidak valid` |
| 403    | Role bukan `admin`            | `{ "message": "Anda tidak memiliki akses ke sumber daya ini" }`   |
| 500    | Kesalahan server              | `{ "message": "Terjadi kesalahan pada server" }`                  |

Akun admin dibuat dengan mengubah kolom `role` langsung di database: `UPDATE users SET role = 'admin' WHERE email = '<email>';`
