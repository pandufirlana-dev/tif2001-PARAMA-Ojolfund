-- 007: email unik tanpa membedakan huruf besar/kecil (A@x.com = a@x.com).
-- Cek duplikat dulu; bila ada baris, gabung/hapus manual sebelum menjalankan file ini:
--   SELECT lower(btrim(email)), count(*) FROM users GROUP BY 1 HAVING count(*) > 1;
UPDATE users SET email = lower(btrim(email)) WHERE email <> lower(btrim(email));
CREATE UNIQUE INDEX IF NOT EXISTS uniq_users_email_lower ON users (lower(email));
