# Kebijakan Keamanan

## Versi yang didukung

| Versi | Didukung |
|---|---|
| 1.0.x | Ya |
| < 1.0 | Tidak |

## Melaporkan celah keamanan

Jangan membuka issue publik untuk celah keamanan. Laporkan secara privat
lewat tab Security repositori ini (Report a vulnerability), atau hubungi
anggota tim:

- Pandu Firlana Putra (DevOps & QA): https://github.com/pandufirlana-dev

Sertakan langkah untuk mereproduksi, dampak yang diperkirakan, dan versi
yang terdampak. Tim akan menanggapi dalam waktu 7 hari.

## Praktik keamanan proyek

- Dependabot alerts dan security updates aktif.
- Secret scanning dan push protection aktif.
- Kredensial (JWT secret, kunci Supabase, DSN Sentry) disimpan di GitHub
  Secrets dan environment Render, tidak pernah di repositori.
