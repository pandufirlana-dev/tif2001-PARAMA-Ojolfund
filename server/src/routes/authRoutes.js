const express = require('express');
const router = express.Router();
const { register, login } = require('../controllers/authController');
const {
  getMe,
  updateMe,
  changePassword,
  uploadAvatar,
} = require('../controllers/profileController');
const uploadReceipt = require('../middlewares/uploadReceipt');
const verifyToken = require('../middlewares/verifyToken');

router.post('/register', register);
router.post('/login', login);
router.get('/me', verifyToken, getMe);
router.put('/me', verifyToken, updateMe);
router.put('/password', verifyToken, changePassword);
router.post('/me/avatar', verifyToken, uploadReceipt.avatar, uploadAvatar);

module.exports = router;
