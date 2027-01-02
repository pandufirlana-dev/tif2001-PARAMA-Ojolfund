const multer = require('multer');

const MAX_FILE_SIZE = 2 * 1024 * 1024; // 2 MB
const ALLOWED_MIME_TYPES = ['image/jpeg', 'image/png', 'image/webp'];

// Berkas hanya ditampung sementara di RAM (bukan folder lokal), karena sistem
// berkas hosting gratis (Render/Koyeb) bersifat sementara dan hilang saat restart.
const upload = multer({
  storage: multer.memoryStorage(),
  limits: { fileSize: MAX_FILE_SIZE, files: 1 },
  fileFilter: (req, file, cb) => {
    if (ALLOWED_MIME_TYPES.includes(file.mimetype)) return cb(null, true);
    const error = new Error('Tipe berkas tidak diizinkan');
    error.code = 'INVALID_FILE_TYPE';
    return cb(error);
  },
});

const makeUpload = (field) => (req, res, next) => {
  upload.single(field)(req, res, (err) => {
    if (!err) return next();
    if (err.code === 'LIMIT_FILE_SIZE') {
      return res.status(400).json({ message: 'Ukuran berkas maksimal 2 MB' });
    }
    if (err.code === 'INVALID_FILE_TYPE') {
      return res.status(400).json({ message: 'Tipe berkas harus JPEG, PNG, atau WebP' });
    }
    if (err.code === 'LIMIT_UNEXPECTED_FILE') {
      return res.status(400).json({ message: `Nama field berkas harus "${field}"` });
    }
    return next(err);
  });
};

module.exports = makeUpload('receipt');
module.exports.avatar = makeUpload('avatar');
