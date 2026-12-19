# Panduan Pengguna OjolFund

Panduan ini untuk driver ojek online yang memakai aplikasi OjolFund di HP Android. Tidak perlu pengetahuan teknis. Tangkapan layar diambil dari aplikasi yang terhubung ke server produksi. Lingkaran merah bernomor pada gambar menjelaskan bagian layar yang disebut di langkah.

Untuk pengembang dan penguji, lihat [README.md](../README.md) dan [api_specifications.md](api_specifications.md).

## 1. Mulai memakai aplikasi

### 1.1 Memasang aplikasi

1. Di HP Android, buka halaman rilis: <https://github.com/pandufirlana-dev/tif2001-PARAMA-Ojolfund/releases>.
2. Pada rilis terbaru, bagian **Assets**, ketuk berkas berakhiran `.apk` untuk mengunduhnya.
3. Buka berkas yang sudah diunduh. Jika HP meminta izin, aktifkan **Instal dari sumber ini** untuk peramban atau pengelola berkas yang Anda pakai, lalu ketuk **Pasang**.
4. Buka aplikasi **ojolfund**.

Syarat: Android 7.0 (API 24) atau lebih baru, dan koneksi internet. Aplikasi mengambil dan menyimpan data di server, jadi tanpa internet daftar transaksi tidak dapat dimuat.

> **Catatan server gratis.** Server berhenti sementara jika lama tidak dipakai. Saat masuk pertama kali setelah lama tidak dipakai, proses bisa memakan sampai satu menit. Tunggu saja dan jangan tutup aplikasi.

### 1.2 Daftar akun

![Layar Daftar](img/user_guide/01c_daftar.png)

Bagian layar: (1) Nama Lengkap, (2) Email, (3) Kata Sandi, (4) Konfirmasi Kata Sandi (ikon mata pada kolom kata sandi menampilkan atau menyembunyikan huruf), (5) tombol **Daftar**, (6) tautan **Masuk** jika Anda sudah punya akun.

1. Di layar awal, ketuk **Mulai Sekarang**. Layar **Daftar** akan terbuka.
2. Isi **Nama Lengkap** (minimal 2 karakter), **Email**, **Kata Sandi** (minimal 8 karakter), dan **Konfirmasi Kata Sandi**.
3. Ketuk **Daftar**. Jika berhasil, Anda langsung masuk ke aplikasi.

Pesan yang mungkin muncul: "Format email tidak valid", "Kata sandi minimal 8 karakter", "Konfirmasi kata sandi tidak sama", atau pesan bahwa email sudah terdaftar. Perbaiki isian lalu ketuk **Daftar** lagi.

### 1.3 Masuk

![Layar Masuk](img/user_guide/01b_masuk.png)

Bagian layar: (1) Email, (2) Kata Sandi, (3) tombol **Masuk**, (4) tautan **Daftar** jika belum punya akun, (5) **Masuk dengan Nomor HP (Demo)**, hanya tampilan contoh.

1. Di layar awal, ketuk tulisan **Masuk** di samping "Sudah punya akun?".
2. Isi email dan kata sandi, lalu ketuk **Masuk**.
3. Jika salah, aplikasi menampilkan pesan bahwa email atau kata sandi tidak valid.

> Tombol **Masuk dengan Nomor HP (Demo)** dan masuk dengan Google hanya tampilan contoh. Data transaksi hanya dapat dimuat jika Anda masuk dengan email dan kata sandi.

### 1.4 Keluar

![Layar Profil](img/user_guide/12_profil.png)

Bagian layar: (1) tab **Profil** di bilah bawah, (2) tombol **Keluar dari Akun Driver** di bagian paling bawah layar. Pengaturan komisi, target, dan pengingat di layar ini masih tampilan contoh.

Buka tab **Profil**, gulir ke bawah, ketuk **Keluar dari Akun Driver**, lalu ketuk **Keluar** pada dialog. Jika sesi Anda berakhir (misalnya kata sandi diganti), aplikasi otomatis kembali ke layar masuk dengan pemberitahuan.

## 2. Mencatat dan mengelola transaksi

Buka tab **Transaksi** di bilah bawah.

![Daftar transaksi dengan penandaan](img/user_guide/02_transaksi_daftar.png)

| No | Bagian | Fungsi |
|---|---|---|
| 1 | Rekap Transaksi | Total pemasukan, pengeluaran, dan sisa untung dari transaksi terbaru yang tampil |
| 2 | Kotak cari | Mencari transaksi berdasarkan kata kunci |
| 3 | Filter jenis | **Semua**, **Pendapatan**, atau **Pengeluaran** |
| 4 | Filter kategori | Menyaring menurut kategori, misalnya GoRide, GrabBike, Maxim |
| 5 | Kartu transaksi | Ketuk untuk melihat detail. Transaksi dikelompokkan per hari beserta ringkasan "Bersih" hari itu |
| 6 | Catat Transaksi Baru | Membuka form transaksi baru |

### 2.1 Mencatat transaksi baru

![Form catat transaksi](img/user_guide/03_form_catat.png)

1. Ketuk **Catat Transaksi Baru** (6 pada gambar sebelumnya).
2. Pilih jenis: **Pengeluaran** atau **Pendapatan** (1).
3. Isi **Nominal** dalam rupiah (2). Di bawah kolom akan tampil format rupiahnya. Nominal harus lebih dari nol.
4. Pilih **Kategori** (3). Untuk pengeluaran: BBM, Parkir, Makan, Lainnya. Untuk pendapatan: GoRide, GrabBike, Maxim, Lainnya.
5. Isi **Judul** (4), misalnya "Isi Pertalite 2 liter". Isi **Keterangan** jika perlu.
6. Pilih **Metode pembayaran** (5): Tunai, Dompet, atau QRIS.
7. Jika punya bukti, ketuk **Pilih foto** (6) untuk melampirkan foto struk. Format JPG, PNG, atau WebP, maksimal 2 MB. Format atau ukuran yang tidak sesuai ditolak dengan pesan galat.
8. Ketuk **Simpan Transaksi** (7).

Transaksi baru langsung muncul di daftar, pada kelompok hari ini.

![Hasil setelah disimpan](img/user_guide/04_hasil_tambah.png)

### 2.2 Melihat detail dan foto struk

Ketuk satu kartu transaksi.

![Detail transaksi](img/user_guide/05_detail_struk.png)

Detail menampilkan nominal dan judul (1), rincian jenis, kategori, waktu, metode, dan keterangan (2), foto struk jika ada (3), serta tombol **Hapus** (4) dan **Ubah** (5).

### 2.3 Mengubah transaksi

![Form ubah transaksi](img/user_guide/06_form_ubah.png)

Dari detail, ketuk **Ubah**. Ganti isian yang salah, lalu ketuk **Simpan Perubahan**. Foto struk lama tetap ada kecuali Anda memilih foto baru.

### 2.4 Menghapus transaksi

![Dialog hapus](img/user_guide/07_dialog_hapus.png)

Dari detail, ketuk **Hapus**. Dialog "Hapus transaksi?" menampilkan judul dan nominalnya. Ketuk **Hapus** untuk mengonfirmasi, atau **Batal**. Transaksi yang sudah dihapus tidak dapat dikembalikan.

## 3. Mencari dan menyaring

### 3.1 Cari berdasarkan kata kunci

![Hasil pencarian](img/user_guide/08_cari.png)

Ketuk kotak **Cari transaksi** dan ketik kata kunci, misalnya "parkir". Pencarian berjalan setelah Anda berhenti mengetik sebentar dan mencari di seluruh transaksi, bukan hanya yang sedang tampil. Jika tidak ada yang cocok, tampil pesan "Tidak ada hasil" dengan saran mencoba kata kunci lain.

### 3.2 Filter jenis dan kategori

![Filter pengeluaran](img/user_guide/09_filter_pengeluaran.png)

Ketuk **Pengeluaran** (1) untuk hanya melihat pengeluaran, atau **Pendapatan** untuk pemasukan. Baris di bawahnya (2) menyaring menurut kategori. Setiap hari menampilkan ringkasan bersih (3) dan kartu transaksi (4). Ketuk **Semua** dan **Semua kategori** untuk menghapus filter.

### 3.3 Memuat lebih banyak

![Tombol muat lebih banyak](img/user_guide/10_muat_lebih_banyak.png)

Daftar dimuat bertahap. Jika masih ada data, di bawah daftar muncul tombol **Muat lebih banyak** beserta sisa jumlahnya. Ketuk untuk menampilkan transaksi berikutnya.

## 4. Ringkasan harian

Buka tab **Beranda**, lalu ketuk **Lihat Detail** pada bagian **Ringkasan Hari Ini**. Layar **Ringkasan Harian** menghitung laporan satu hari dari server. Kartu kecil di Beranda hanya pratinjau berisi angka contoh, jadi pakai layar Ringkasan Harian untuk angka yang sebenarnya.

![Ringkasan harian](img/user_guide/11_ringkasan_harian.png)

| No | Bagian | Arti |
|---|---|---|
| 1 | Pemilih tanggal | Panah kiri ke hari sebelumnya, panah kanan ke hari berikutnya (tidak bisa melewati hari ini) |
| 2 | Untung Bersih Riil | Kotor dikurangi komisi aplikasi dan pengeluaran operasional. Angka negatif berarti pengeluaran hari itu lebih besar dari pendapatan |
| 3 | Kartu statistik | Jumlah order, rata-rata bersih per trip, komisi aplikasi beserta persentasenya, dan jumlah catatan pengeluaran |
| 4 | Kontribusi Platform Mitra | Pendapatan per aplikasi (GoRide, GrabBike, Maxim, lainnya) beserta porsinya |

Di bagian bawah ada rincian biaya operasional (BBM, Parkir, lainnya) dan tombol **Bagikan Rekap Cuan ke Komunitas** untuk membagikan ringkasan sebagai teks. Jika hari itu belum ada catatan, tampil pesan "Belum ada catatan".

## 5. Pemecahan masalah

| Masalah | Penyebab dan solusi |
|---|---|
| "Tidak dapat terhubung ke server. Periksa koneksi internet kamu." | HP tidak punya internet, atau server sedang bangun. Periksa koneksi, tunggu sampai satu menit, lalu ketuk **Coba lagi** |
| "Token tidak ditemukan" | Anda masuk lewat jalur demo (Google atau nomor HP). Keluar, lalu masuk dengan email dan kata sandi |
| Aplikasi kembali ke layar masuk sendiri | Sesi berakhir. Masuk lagi |
| Foto struk ditolak | Gunakan JPG, PNG, atau WebP dengan ukuran maksimal 2 MB |
| Beranda, Shift, Kendaraan, Target, Laporan, dan Komunitas berisi angka contoh | Layar tersebut masih pratinjau dan belum terhubung ke server. Data yang Anda catat ada di tab Transaksi dan Ringkasan Harian |
