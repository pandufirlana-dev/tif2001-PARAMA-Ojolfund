const { createClient } = require('@supabase/supabase-js');

let client = null;

// Nama bucket sesuai docs/cloud_setup.md (bucket publik "ojolfund-media").
const getBucket = () => process.env.SUPABASE_BUCKET || 'ojolfund-media';

// Dibuat saat pertama dipakai agar server tetap bisa start tanpa kunci Supabase.
const getClient = () => {
  if (!client) {
    if (!process.env.SUPABASE_URL || !process.env.SUPABASE_SERVICE_ROLE_KEY) {
      throw new Error('SUPABASE_URL dan SUPABASE_SERVICE_ROLE_KEY belum diatur');
    }
    client = createClient(process.env.SUPABASE_URL, process.env.SUPABASE_SERVICE_ROLE_KEY, {
      auth: { persistSession: false },
    });
  }
  return client;
};

// Mengunggah buffer ke Supabase Storage dan mengembalikan URL publiknya.
// Path: receipts/<userId>/<idTransaksi>-<waktu>.<ext> (UUID acak, sulit ditebak).
const saveReceipt = async ({ userId, transactionId, buffer, contentType, extension }) => {
  const supabase = getClient();
  const bucket = getBucket();
  const path = `receipts/${userId}/${transactionId}-${Date.now()}.${extension}`;

  const { error } = await supabase.storage
    .from(bucket)
    .upload(path, buffer, { contentType, upsert: false });
  if (error) throw error;

  const { data } = supabase.storage.from(bucket).getPublicUrl(path);
  return data.publicUrl;
};

const pathFromPublicUrl = (url) => {
  if (typeof url !== 'string') return null;
  const marker = `/object/public/${getBucket()}/`;
  const index = url.indexOf(marker);
  if (index === -1) return null;
  return decodeURIComponent(url.slice(index + marker.length).split('?')[0]);
};

// Menghapus berkas lama. Kegagalan hanya dicatat, tidak menggagalkan permintaan.
const removeReceiptByUrl = async (url) => {
  const path = pathFromPublicUrl(url);
  if (!path) return;
  try {
    const { error } = await getClient().storage.from(getBucket()).remove([path]);
    if (error) console.warn('Gagal menghapus berkas lama:', error.message);
  } catch (err) {
    console.warn('Gagal menghapus berkas lama:', err.message);
  }
};

module.exports = { saveReceipt, removeReceiptByUrl, pathFromPublicUrl };
