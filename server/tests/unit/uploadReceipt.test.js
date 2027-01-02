let mockMulterOptions = null;
let mockUploadError = null;

jest.mock('multer', () => {
  const multer = (options) => {
    mockMulterOptions = options;
    return { single: () => (req, res, callback) => callback(mockUploadError) };
  };
  multer.memoryStorage = () => ({ kind: 'memory' });
  return multer;
});

const uploadReceipt = require('../../src/middlewares/uploadReceipt');
const { createRes } = require('../helpers/mockRes');

const run = (error) => {
  mockUploadError = error;
  const res = createRes();
  const next = jest.fn();
  uploadReceipt({}, res, next);
  return { res, next };
};

describe('middleware uploadReceipt (konfigurasi Multer)', () => {
  test('berkas ditampung di memori, maksimal 2 MB dan satu berkas', () => {
    expect(mockMulterOptions.storage).toEqual({ kind: 'memory' });
    expect(mockMulterOptions.limits.fileSize).toBe(2 * 1024 * 1024);
    expect(mockMulterOptions.limits.files).toBe(1);
  });

  test('F11 fileFilter menerima JPEG, PNG, dan WebP', () => {
    ['image/jpeg', 'image/png', 'image/webp'].forEach((mimetype) => {
      const cb = jest.fn();
      mockMulterOptions.fileFilter({}, { mimetype }, cb);
      expect(cb).toHaveBeenCalledWith(null, true);
    });
  });

  test('F13 fileFilter menolak tipe lain (teks, GIF, PDF, skrip)', () => {
    ['text/plain', 'image/gif', 'application/pdf', 'application/javascript'].forEach((mimetype) => {
      const cb = jest.fn();
      mockMulterOptions.fileFilter({}, { mimetype }, cb);
      expect(cb.mock.calls[0][0].code).toBe('INVALID_FILE_TYPE');
    });
  });
});

describe('middleware uploadReceipt (pemetaan galat)', () => {
  test('tanpa galat → lanjut ke handler berikutnya', () => {
    const { res, next } = run(null);
    expect(next).toHaveBeenCalledTimes(1);
    expect(res.status).not.toHaveBeenCalled();
  });

  test('F12 berkas lebih dari 2 MB → 400', () => {
    const { res, next } = run({ code: 'LIMIT_FILE_SIZE' });
    expect(res.status).toHaveBeenCalledWith(400);
    expect(res.json).toHaveBeenCalledWith({ message: 'Ukuran berkas maksimal 2 MB' });
    expect(next).not.toHaveBeenCalled();
  });

  test('F13 tipe berkas tidak diizinkan → 400', () => {
    const { res, next } = run({ code: 'INVALID_FILE_TYPE' });
    expect(res.status).toHaveBeenCalledWith(400);
    expect(res.json).toHaveBeenCalledWith({ message: 'Tipe berkas harus JPEG, PNG, atau WebP' });
    expect(next).not.toHaveBeenCalled();
  });

  test('nama field salah → 400', () => {
    const { res } = run({ code: 'LIMIT_UNEXPECTED_FILE' });
    expect(res.status).toHaveBeenCalledWith(400);
  });

  test('galat tak dikenal diteruskan ke penangan galat Express', () => {
    const boom = new Error('aneh');
    const { res, next } = run(boom);
    expect(next).toHaveBeenCalledWith(boom);
    expect(res.status).not.toHaveBeenCalled();
  });
});

describe('middleware uploadReceipt.avatar', () => {
  test('pesan galat field menyebut "avatar"', () => {
    mockUploadError = { code: 'LIMIT_UNEXPECTED_FILE' };
    const res = createRes();
    uploadReceipt.avatar({}, res, jest.fn());
    expect(res.status).toHaveBeenCalledWith(400);
    expect(res.json).toHaveBeenCalledWith({ message: 'Nama field berkas harus "avatar"' });
  });
});
