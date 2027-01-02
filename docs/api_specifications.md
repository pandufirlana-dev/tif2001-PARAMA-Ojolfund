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
| password | string | Ya    | 8 karakter sampai 72 byte (batas bcrypt)                   |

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
| 400    | Password lebih dari 72 byte                            | `{ "message": "Password maksimal 72 byte" }`                               |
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
  "user": {
    "id": "uuid", "name": "Andi Driver", "email": "andi@example.com", "role": "user",
    "phone": "081234567890", "area_narik": "Kediri Kota", "avatar_url": "https://...",
    "created_at": "2026-12-26T19:29:51.478Z"
  }
}
```

`phone`, `area_narik`, dan `avatar_url` bernilai `null` bila belum diisi. Data dibaca dari tabel `users`, bukan dari isi token.

Galat: `401` dengan pesan `Token tidak ditemukan` atau `Token tidak valid` (lihat bagian 4); `401 Akun tidak ditemukan, silakan login ulang` bila akunnya sudah dihapus.

## 3b. Ubah profil: `PUT /auth/me`

Butuh `Authorization`. Perubahan **sebagian**: hanya kunci yang dikirim yang diubah; kunci yang tidak dikirim dibiarkan; nilai kosong (`""` atau `null`) mengosongkan kolom opsional. Email tidak dapat diubah.

| Field | Aturan |
| ----- | ------ |
| `name` | maks 100 karakter, tidak boleh kosong bila dikirim |
| `phone` | 8 sampai 15 digit, boleh diawali `+` |
| `area_narik` | maks 100 karakter |
| `avatar_url` | tautan `https://`, maks 500 karakter |

`200 { message: "Profil diperbarui", user: { ...seperti GET /auth/me } }`. Galat `400` (aturan di atas, atau `Tidak ada data yang diubah`), `401`.

## 3c. Ganti kata sandi: `PUT /auth/password`

Butuh `Authorization`. Body `{ "current_password": "...", "new_password": "..." }`. Kata sandi baru 8 sampai 72 byte dan harus berbeda dari yang lama.

`200 { message: "Kata sandi diperbarui" }`. Kata sandi lama yang salah menghasilkan **`400 "Kata sandi lama salah"`** (bukan 401, supaya klien tidak mengira sesi berakhir). Token yang sudah terbit tetap berlaku sampai kedaluwarsa (24 jam). Endpoint ini ikut batas laju bagian 4a.

> `GET /debug-sentry` hanya ada di luar production dan sengaja tidak menjadi bagian kontrak.

## 3d. Foto profil: `POST /auth/me/avatar`

Butuh `Authorization`. `multipart/form-data` dengan satu berkas pada field **`avatar`** (JPEG, PNG, atau WebP, maksimal 2 MB; isi berkas diperiksa, bukan hanya header). Berkas disimpan di Supabase Storage (`avatars/<userId>/...`) dan `avatar_url` diisi otomatis; foto lama dihapus setelah yang baru tersimpan.

`200 { message: "Foto profil diperbarui", user: { ...seperti GET /auth/me } }`. Galat `400` (berkas tidak ada, bukan gambar, terlalu besar, atau nama field bukan `avatar`), `401`, `500` bila penyimpanan cloud gagal (kolom tidak berubah). Endpoint ini ikut batas laju bagian 4a.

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

Tersedia di `GET /reports` (bagian 22) berkat tabel shift dan kendaraan. Belum tersedia: order batal, durasi on-bid,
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

---

# Modul lanjutan (v1.0.0, tanpa modul Komunitas)

Semua endpoint di bawah ini memerlukan `Authorization: Bearer <token>` dan **hanya menyentuh data milik pemilik token** (data orang lain terlihat seperti `404`, dan menautkan ID milik orang lain ditolak `400 "<field> tidak ditemukan"`). Format galat sama dengan bagian 7. Server hanya menyimpan data mentah; angka turunan (progres amplop, "disisihkan per hari", persen target) dihitung di aplikasi.

## 14. Pola CRUD standar

Berlaku untuk `vehicles`, `service-reminders`, `fuel-logs`, `shifts`, `envelopes`, `bills`:

| Metode | Path | Hasil |
| ------ | ---- | ----- |
| GET | `/<sumber>?page=&limit=` (+ filter sumber itu) | `200 { data: [...], pagination }` (default 10, maks 50) |
| POST | `/<sumber>` | `201 { message, data }` |
| GET | `/<sumber>/:id` | `200 { data }` / `404` |
| PUT | `/<sumber>/:id` | `200 { message, data }` (mengganti seluruh isian; field opsional yang tidak dikirim menjadi `null`/bawaan, kecuali yang bertanda "dipertahankan") |
| DELETE | `/<sumber>/:id` | `200 { message }` / `404` |

Validasi gagal `400 { message }`, ID bukan UUID `400 "ID tidak valid"`. Setiap respons berisi `id`, `created_at`, `updated_at`. Tanggal `YYYY-MM-DD`, waktu ISO 8601, uang bilangan bulat rupiah.

## 15. Kendaraan: `/vehicles`

| Field | Tipe | Aturan |
| ----- | ---- | ------ |
| `name` | string | wajib, maks 100 |
| `plate` | string | opsional, maks 20 |
| `odometer_km` | integer | bawaan 0, 0 s.d. 10.000.000 |
| `standard_km_per_l` | number | opsional, 0,1 s.d. 100 |
| `manufacture_year` | integer | opsional, 1980 s.d. 2100 |
| `main_fuel` | string | opsional: `pertalite`, `pertamax`, `shell_super`, `lainnya` |
| `tank_capacity_l` | number | opsional, 0,1 s.d. 100 (liter) |
| `is_primary` | boolean | bawaan false; bila true, motor lain milik user ini otomatis menjadi false |

## 16. Pengingat servis: `/service-reminders`

Filter: `vehicle_id`. Urut: jatuh tempo terdekat.

| Field | Tipe | Aturan |
| ----- | ---- | ------ |
| `vehicle_id` | UUID | wajib, kendaraan milik sendiri |
| `name` | string | wajib, maks 100 (mis. "Oli Mesin MPX2") |
| `component` | string | opsional, maks 100 (mis. "Roller") |
| `estimated_cost` | integer | opsional, estimasi biaya rupiah |
| `interval_km` | integer | opsional, 1 s.d. 1.000.000 |
| `last_service_km` | integer | opsional |
| `due_date` | date | opsional |
| `notes` | string | opsional, maks 500 |

## 17. Catatan BBM: `/fuel-logs`

Filter: `vehicle_id`, `transaction_id`, `date_from`, `date_to` (hari WIB). Urut: terbaru. Server tidak membuat transaksi otomatis; aplikasi boleh mengirim `transaction_id` dari transaksi `bbm` yang ia buat sendiri.

| Field | Tipe | Aturan |
| ----- | ---- | ------ |
| `vehicle_id`, `transaction_id` | UUID | opsional, milik sendiri |
| `fuel_type` | string | wajib: `pertalite`, `pertamax`, `shell_super`, `lainnya` |
| `price_per_liter` | integer | wajib, 1 s.d. 1.000.000 |
| `amount` | integer | wajib, rupiah dibayar |
| `odometer_km` | integer | opsional |
| `station` | string | opsional, maks 100 |
| `payment_method` | string | `tunai` (bawaan), `dompet`, `qris`, `debit` |
| `notes` | string | opsional, maks 500 |
| `filled_at` | ISO 8601 | opsional, bawaan sekarang (dipertahankan saat PUT) |

Respons menambah `liters` = `amount / price_per_liter` (2 desimal).

## 18. Shift: `/shifts`

Filter: `vehicle_id`, `date_from`, `date_to`. Satu driver hanya boleh punya **satu shift aktif** (`ended_at` kosong); memulai yang kedua → `409 "Masih ada shift yang sedang berjalan, selesaikan dulu"`.

| Field | Tipe | Aturan |
| ----- | ---- | ------ |
| `vehicle_id` | UUID | opsional |
| `started_at` | ISO 8601 | bawaan sekarang (dipertahankan saat PUT) |
| `ended_at` | ISO 8601 | opsional, tidak boleh sebelum `started_at` |
| `paused_at` | ISO 8601 | opsional |
| `paused_total_seconds` | integer | bawaan 0 |
| `start_odometer_km` | integer | opsional, odometer awal |
| `end_odometer_km` | integer | opsional, odometer akhir; tidak boleh lebih kecil dari `start_odometer_km` (`400`) |
| `active_platforms` | array | opsional, isi dari `gojek`, `grab`, `maxim`, `lainnya` |
| `start_capital` | integer | bawaan 0, modal awal rupiah |
| `notes` | string | opsional |

Respons menambah `is_active`, `duration_seconds` (durasi bersih tanpa jeda), dan `distance_km` (`end_odometer_km` dikurangi `start_odometer_km`; `null` bila salah satunya kosong). Pada `GET /shifts` dan `GET /shifts/:id` ikut `income_gross`, `commission_total`, `income_net`, `expense_total`, `profit`, dan `order_count` (dihitung dari transaksi yang membawa `shift_id` shift itu). Respons POST, PUT, `pause`, `resume`, dan `finish` tidak memuatnya.

Rute khusus (jam server jadi acuan; sebaiknya dipakai daripada PUT):

| Metode | Path | Hasil |
| ------ | ---- | ----- |
| GET | `/shifts/active` | `200 { data: shift \| null }` |
| POST | `/shifts/:id/pause` | jeda; `409` bila sudah dijeda atau selesai |
| POST | `/shifts/:id/resume` | lanjut (menambah `paused_total_seconds`); `409` bila tidak sedang dijeda |
| POST | `/shifts/:id/finish` | selesai; body opsional `{ "end_odometer_km": 1042 }`; `400` bila nilai tidak valid atau lebih kecil dari odometer awal; `409` bila sudah selesai |

Transaksi (bagian 9) kini menerima `shift_id` (opsional, shift milik sendiri) dan mengembalikannya; `GET /transactions?shift_id=<uuid>` menyaring per shift. Via `PUT`, `shift_id` yang tidak dikirim dibiarkan (tidak bisa dilepas lewat PUT).

## 19. Rencana: `GET /plan`, `PUT /plan`

`PUT` body `{ "monthly_target": 6000000, "emergency_target": 3000000, "daily_target": 250000, "emergency_percent": 10 }` (integer >= 0, bawaan 0; `emergency_percent` 0 s.d. 100), `200 { message, data }`. `GET` mengembalikan `{ data: { monthly_target, emergency_target, daily_target, emergency_percent, updated_at } }` (nol bila belum pernah disimpan).

## 20. Amplop dan tagihan: `/envelopes`, `/bills`

`/envelopes`: `title` (wajib, maks 100), `amount` (wajib, anggaran), `spent` (bawaan 0), `icon` (opsional, maks 30, nama ikon), `opening_balance` (saldo awal, bawaan 0), `auto_save` (boolean, penanda preferensi sisih otomatis, bawaan false; server tidak bertindak atas nilainya), `notes`.

`/bills` (cicilan/leasing dan tagihan; filter `kind`, `paid`): `kind` (`leasing` atau `bill`, bawaan `bill`), `name` (wajib), `amount` (wajib, >= 1), `due_date` (opsional), `paid` (boolean, bawaan false), `remaining_tenor` (opsional, sisa tenor dalam bulan, 0 s.d. 600), `remind_days_before` (pengingat berapa hari sebelum jatuh tempo, bawaan 3, 0 s.d. 30). Respons menambah `days_until_due` (sisa hari terhadap tanggal WIB, negatif bila lewat tempo; `null` tanpa `due_date`) dan `remind_now` (`true` bila belum lunas dan `days_until_due <= remind_days_before`, termasuk yang sudah lewat tempo). Server tidak mengirim notifikasi: aplikasi menjadwalkan alarm lokal dari nilai ini. Urut: belum lunas dulu, jatuh tempo terdekat.

## 21. Dana darurat: `GET /savings`, `POST /savings`

Buku besar tambah-saja (tanpa ubah/hapus). `POST` body `{ "amount": 200000, "notes": "...", "occurred_at": "..." }`: positif = setoran, negatif = penarikan, `0` ditolak. Penarikan melebihi saldo → `400 "Saldo dana darurat tidak cukup"`. `201 { data: { id, amount, notes, occurred_at, balance } }`.
`GET` → `{ data: { balance, entries: [50 terbaru] } }`.

**Aturan sisih otomatis (dikerjakan aplikasi, bukan server):** setelah mencatat transaksi pemasukan, bila `emergency_percent` pada `GET /plan` lebih dari 0, aplikasi mengirim `POST /savings` dengan `amount = round(pemasukan × emergency_percent / 100)` dan `notes` yang menyebut transaksinya. Server tidak menyisihkan sendiri dan tidak mencegah kiriman ganda, jadi aplikasi harus mengirim satu kali per transaksi. Transaksi yang kemudian diubah atau dihapus tidak menyesuaikan setoran otomatis.

## 22. Laporan: `GET /reports`

Query: `period` = `weekly` (bawaan) | `monthly` | `custom`.
- `weekly`: Senin-Minggu pekan yang memuat `date` (bawaan hari ini WIB).
- `monthly`: bulan kalender yang memuat `date`.
- `custom`: `date_from` dan `date_to` wajib, maksimal 366 hari.

```json
{ "data": {
  "period": "weekly", "date_from": "2026-12-21", "date_to": "2026-12-27",
  "income_gross": 230000, "commission_total": 46000, "income_net": 184000,
  "expense_total": 25000, "profit": 159000,
  "previous": { "date_from": "2026-12-14", "date_to": "2026-12-20", "profit": 0 },
  "delta_amount": 159000, "delta_percent": null,
  "work_seconds": 26630, "profit_per_hour": 21495,
  "distance_km": 100, "liters": 2, "km_per_l": 50,
  "best_day": { "date": "2026-12-21", "profit": 80000 },
  "bars": [ { "label": "2026-12-21", "gross": 100000, "net": 80000 } ]
} }
```

- `profit` = pemasukan bersih (setelah komisi) - pengeluaran. Bar `gross` = pemasukan kotor, `net` = laba hari itu.
- `previous`: periode pembanding (weekly/custom: rentang sama panjang tepat sebelumnya; monthly: bulan sebelumnya). `delta_percent` = `null` bila laba periode lalu 0.
- `bars`: satu per hari (weekly, custom <= 31 hari); per pekan dengan label hari Senin (monthly, custom > 31 hari). Hari tanpa data bernilai 0.
- `best_day`: hari dengan laba tertinggi; `null` bila tidak ada hari berlaba positif.
- `work_seconds`: total durasi bersih shift yang dimulai pada rentang itu; `profit_per_hour` `null` bila 0.
- `distance_km`, `liters`, `km_per_l`: dari catatan BBM ber-odometer dalam rentang (metode tangki-penuh: liter pengisian terakhir tidak dihitung); `null` bila kurang dari 2 catatan.
