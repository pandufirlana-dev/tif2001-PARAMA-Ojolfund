# Simulasi dan SOP Penyelesaian Merge Conflict

Dokumen ini mencatat simulasi merge conflict (Sprint 2, Pertemuan 11) memakai `git merge` dan `git rebase`, beserta SOP untuk repositori tim.

## 1. Penyebab Konflik

Konflik terjadi ketika dua branch mengubah **baris yang sama** pada berkas yang sama, lalu Git tidak bisa memilih salah satunya secara otomatis. Berkas yang paling sering mengalami hal ini: `routes`, `build.gradle.kts`, `libs.versions.toml`, `package.json`, dan `OjolFundApp.kt` (navigasi).

Penanda konflik di dalam berkas:

```
<<<<<<< HEAD
(kode milik branch yang sedang aktif)
=======
(kode dari branch lain)
>>>>>>> nama-branch-lain
```

## 2. Simulasi (repositori latihan terpisah)

Simulasi dijalankan di folder latihan yang **tidak terhubung ke GitHub** (tanpa remote), sehingga aman dan tidak memengaruhi repositori tim.

Skenario: branch `feat/page-size-a` mengubah `PAGE_SIZE = 10` menjadi `20`, sedangkan `feat/page-size-b` mengubahnya menjadi `50`. Branch A di-merge ke `main` lebih dulu, lalu branch B harus disinkronkan dan akan konflik.

### 2.1 Menyiapkan repositori latihan

```bash
mkdir ~/conflict-lab && cd ~/conflict-lab
git init -b main
printf '# Conflict Lab\n\nAPI_BASE_URL = http://10.0.2.2:5000/api/v1/\nPAGE_SIZE = 10\n' > conflict_lab.md
git add . && git commit -m "chore: init conflict lab"

git checkout -b feat/page-size-a
sed -i 's/^PAGE_SIZE = 10/PAGE_SIZE = 20/' conflict_lab.md
git commit -am "feat: set default page size to 20"

git checkout main && git checkout -b feat/page-size-b
sed -i 's/^PAGE_SIZE = 10/PAGE_SIZE = 50/' conflict_lab.md
git commit -am "feat: set page size to 50"

git checkout main
git merge --no-ff feat/page-size-a -m "merge: feat/page-size-a"
git branch feat/page-size-b-copy feat/page-size-b
```

### 2.2 Variasi 1: `git merge`

```bash
git checkout feat/page-size-b
git merge main
```

Hasil: Git berhenti dengan pesan `CONFLICT (content): Merge conflict in conflict_lab.md`, dan `git status` menampilkan `UU conflict_lab.md`.

Langkah penyelesaian:
1. Buka `conflict_lab.md` di editor, hapus penanda `<<<<<<<`, `=======`, dan `>>>>>>>`, lalu gabungkan logika kedua sisi:
   ```
   PAGE_SIZE = 20
   MAX_PAGE_SIZE = 50
   ```
2. Tandai selesai dan buat commit merge:
   ```bash
   git add conflict_lab.md
   git commit -m "chore(merge): resolve page size conflict with main"
   git log --oneline --graph
   ```

Hasil: riwayat **bercabang** dan memuat satu commit merge tambahan.

### 2.3 Variasi 2: `git rebase`

```bash
git checkout feat/page-size-b-copy
git rebase main
```

Hasil: rebase berhenti dengan `Could not apply ... feat: set page size to 50`, dan `git status` menampilkan `UU conflict_lab.md`.

Langkah penyelesaian:
1. Selesaikan konflik di editor dengan isi yang sama seperti di atas.
2. Tandai dan lanjutkan (**jangan** memakai `git commit` saat rebase):
   ```bash
   git add conflict_lab.md
   git rebase --continue
   git log --oneline --graph
   ```
3. Kalau merasa salah langkah: `git rebase --abort` mengembalikan keadaan sebelum rebase.

Hasil: riwayat **lurus** tanpa commit merge tambahan.

## 3. Perbandingan

| Aspek | `git merge` | `git rebase` |
|---|---|---|
| Riwayat | Bercabang, ada commit merge | Lurus |
| Hash commit lama | Tidak berubah | Ditulis ulang (hash baru) |
| Cara membatalkan | `git merge --abort` | `git rebase --abort` |
| Setelah push (cabang sudah di remote) | `git push` biasa | `git push --force-with-lease` |
| Risiko | Riwayat lebih ramai | Berbahaya jika cabang dipakai bersama orang lain |
| Rekomendasi tim | Default untuk tim | Untuk cabang pribadi yang belum dipakai orang lain |

## 4. SOP di Repositori Tim

1. Simpan pekerjaan lokal: `git status`, `git add`, `git commit`.
2. Perbarui `main` lokal: `git checkout main && git pull origin main`.
3. Kembali ke branch fitur: `git checkout feat/nama-fitur`.
4. Sinkronkan: `git merge main` (default tim) atau `git rebase origin/main` (cabang pribadi).
5. Jika konflik: buka berkas yang bertanda `UU`, diskusikan dengan pemilik kode terkait, gabungkan logika dengan benar, lalu hapus seluruh penanda konflik.
6. Jalankan aplikasi atau unit test di lokal untuk memastikan tidak ada galat setelah penggabungan:
   - Server: `cd server && npm test`
   - Mobile: `cd mobile && ./gradlew testDebugUnitTest`
7. `git add` berkas yang sudah diperbaiki, lalu `git commit` (merge) atau `git rebase --continue` (rebase).
8. Push: `git push origin feat/nama-fitur`. Setelah rebase gunakan `git push --force-with-lease origin feat/nama-fitur`.

Aturan penting:
- **Jangan pernah** memakai `--force` atau `--force-with-lease` pada `main` (dilindungi branch protection).
- Jangan rebase cabang yang sedang dipakai orang lain.
- Jangan menyelesaikan konflik pada berkas rahasia dengan meng-commit `.env`. Pastikan `git status` bersih dari berkas rahasia sebelum commit.

## 5. Bukti Simulasi

Tangkapan layar terminal dari simulasi (konflik muncul, `git status` bertanda `UU`, hasil `git log --oneline --graph` untuk merge dan rebase) dilampirkan pada PR yang memuat dokumen ini.
