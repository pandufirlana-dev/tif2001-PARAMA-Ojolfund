-- OPSIONAL: data contoh agar demo punya lebih dari 10 baris (paginasi) dan rekap terisi.
-- 1) Daftarkan dulu akun demo lewat aplikasi atau Thunder Client:
--      email demo.driver@example.com, password Demo12345
-- 2) Jalankan SEKALI saja di Supabase SQL Editor.

INSERT INTO transactions
  (user_id, type, category, platform, amount, commission_percent, payment_method, title, occurred_at)
SELECT u.id, 'income', 'order',
       (ARRAY['gojek', 'grab', 'maxim'])[1 + (g % 3)],
       15000 + (g * 1500), 20, 'dompet',
       'Order demo #' || g,
       NOW() - ((g * 2) || ' hours')::interval
FROM users u, generate_series(1, 18) AS g
WHERE u.email = 'demo.driver@example.com';

INSERT INTO transactions
  (user_id, type, category, platform, amount, commission_percent, payment_method, title, occurred_at)
SELECT u.id, 'expense',
       (ARRAY['bbm', 'parkir', 'makan', 'servis'])[1 + (g % 4)],
       NULL, 5000 + (g * 2500), 0, 'tunai',
       'Pengeluaran demo #' || g,
       NOW() - ((g * 3) || ' hours')::interval
FROM users u, generate_series(1, 6) AS g
WHERE u.email = 'demo.driver@example.com';

-- Untuk menghapus data contoh:
-- DELETE FROM transactions WHERE title LIKE '%demo #%';
