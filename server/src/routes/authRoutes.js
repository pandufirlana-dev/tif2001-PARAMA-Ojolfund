const express = require('express');
const router = express.Router();
const { register, login } = require('../controllers/authController');
const { getMe, updateMe, changePassword } = require('../controllers/profileController');
const verifyToken = require('../middlewares/verifyToken');

router.post('/register', register);
router.post('/login', login);
router.get('/me', verifyToken, getMe);
router.put('/me', verifyToken, updateMe);
router.put('/password', verifyToken, changePassword);

module.exports = router;
