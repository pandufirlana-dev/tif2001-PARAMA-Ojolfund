// Dipasang setelah verifyToken. shortcut: peran dibaca dari JWT, jadi perubahan role baru berlaku setelah token kedaluwarsa (24 jam).
const requireRole =
  (...roles) =>
  (req, res, next) => {
    if (!req.user) return res.status(401).json({ message: 'Token tidak ditemukan' });
    if (!roles.includes(req.user.role)) {
      return res.status(403).json({ message: 'Anda tidak memiliki akses ke sumber daya ini' });
    }
    next();
  };

module.exports = requireRole;
