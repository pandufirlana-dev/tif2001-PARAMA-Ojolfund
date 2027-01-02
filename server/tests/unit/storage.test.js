const mockUpload = jest.fn();
const mockGetPublicUrl = jest.fn();
const mockRemove = jest.fn();
let mockBucketUsed = null;

jest.mock('@supabase/supabase-js', () => ({
  createClient: () => ({
    storage: {
      from: (bucket) => {
        mockBucketUsed = bucket;
        return { upload: mockUpload, getPublicUrl: mockGetPublicUrl, remove: mockRemove };
      },
    },
  }),
}));

const {
  saveReceipt,
  saveAvatar,
  removeReceiptByUrl,
  pathFromPublicUrl,
} = require('../../src/config/storage');

const PUBLIC_URL =
  'https://abc.supabase.co/storage/v1/object/public/ojolfund-media/receipts/u/t-1.jpg';

beforeEach(() => {
  process.env.SUPABASE_URL = 'https://abc.supabase.co';
  process.env.SUPABASE_SERVICE_ROLE_KEY = 'kunci-uji';
  delete process.env.SUPABASE_BUCKET;
  mockUpload.mockReset();
  mockGetPublicUrl.mockReset();
  mockRemove.mockReset();
  mockBucketUsed = null;
  jest.spyOn(console, 'warn').mockImplementation(() => {});
});

afterEach(() => {
  jest.restoreAllMocks();
});

describe('saveReceipt', () => {
  const args = {
    userId: 'user-1',
    transactionId: 'tx-1',
    buffer: Buffer.from([0xff, 0xd8, 0xff]),
    contentType: 'image/jpeg',
    extension: 'jpg',
  };

  test('F11 mengunggah ke bucket ojolfund-media dan mengembalikan URL publik', async () => {
    mockUpload.mockResolvedValue({ error: null });
    mockGetPublicUrl.mockReturnValue({ data: { publicUrl: PUBLIC_URL } });

    const url = await saveReceipt(args);

    expect(url).toBe(PUBLIC_URL);
    expect(mockBucketUsed).toBe('ojolfund-media');
    const [path, buffer, options] = mockUpload.mock.calls[0];
    expect(path).toMatch(/^receipts\/user-1\/tx-1-\d+\.jpg$/);
    expect(buffer).toBe(args.buffer);
    expect(options).toEqual({ contentType: 'image/jpeg', upsert: false });
  });

  test('nama bucket bisa diganti lewat SUPABASE_BUCKET', async () => {
    process.env.SUPABASE_BUCKET = 'bucket-lain';
    mockUpload.mockResolvedValue({ error: null });
    mockGetPublicUrl.mockReturnValue({ data: { publicUrl: PUBLIC_URL } });
    await saveReceipt(args);
    expect(mockBucketUsed).toBe('bucket-lain');
  });

  test('galat dari Supabase dilempar ke pemanggil', async () => {
    mockUpload.mockResolvedValue({ error: new Error('bucket tidak ada') });
    let caught = null;
    try {
      await saveReceipt(args);
    } catch (err) {
      caught = err;
    }
    expect(caught.message).toBe('bucket tidak ada');
  });
});

describe('saveAvatar', () => {
  test('path avatars/<userId>/<waktu>.<ext> di bucket yang sama', async () => {
    mockUpload.mockResolvedValue({ error: null });
    mockGetPublicUrl.mockReturnValue({ data: { publicUrl: PUBLIC_URL } });
    const buffer = Buffer.from([0xff, 0xd8, 0xff]);

    const url = await saveAvatar({
      userId: 'user-1',
      buffer,
      contentType: 'image/jpeg',
      extension: 'jpg',
    });

    expect(url).toBe(PUBLIC_URL);
    expect(mockUpload.mock.calls[0][0]).toMatch(/^avatars\/user-1\/\d+\.jpg$/);
  });
});

describe('pathFromPublicUrl', () => {
  test('mengambil path berkas dari URL publik', () => {
    expect(pathFromPublicUrl(PUBLIC_URL)).toBe('receipts/u/t-1.jpg');
  });

  test('query string dibuang', () => {
    expect(pathFromPublicUrl(`${PUBLIC_URL}?t=1`)).toBe('receipts/u/t-1.jpg');
  });

  test('URL dari bucket lain atau bukan teks → null', () => {
    expect(
      pathFromPublicUrl('https://abc.supabase.co/storage/v1/object/public/lain/a.png'),
    ).toBeNull();
    expect(pathFromPublicUrl(null)).toBeNull();
  });
});

describe('removeReceiptByUrl', () => {
  test('menghapus berkas berdasarkan path dari URL', async () => {
    mockRemove.mockResolvedValue({ error: null });
    await removeReceiptByUrl(PUBLIC_URL);
    expect(mockRemove).toHaveBeenCalledWith(['receipts/u/t-1.jpg']);
  });

  test('URL asing diabaikan tanpa memanggil storage', async () => {
    await removeReceiptByUrl('https://situs-lain.com/gambar.jpg');
    expect(mockRemove).not.toHaveBeenCalled();
  });

  test('kegagalan menghapus tidak melempar galat', async () => {
    mockRemove.mockRejectedValue(new Error('jaringan putus'));
    await removeReceiptByUrl(PUBLIC_URL);
    expect(mockRemove).toHaveBeenCalledTimes(1);
  });
});
