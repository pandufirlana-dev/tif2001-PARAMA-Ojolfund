const express = require('express');
const verifyToken = require('../middlewares/verifyToken');
const uploadReceipt = require('../middlewares/uploadReceipt');
const controller = require('../controllers/transactionController');
const summaryController = require('../controllers/summaryController');

const router = express.Router();

// Semua endpoint transaksi memerlukan token JWT.
router.use(verifyToken);

router.get('/', controller.listTransactions);
router.get('/summary', summaryController.getSummary); // harus sebelum '/:id' // ringkasan harian
router.post('/', controller.createTransaction);
router.get('/:id', controller.getTransaction);
router.put('/:id', controller.updateTransaction);
router.delete('/:id', controller.deleteTransaction);
router.post('/:id/receipt', uploadReceipt, controller.uploadReceiptImage);

module.exports = router;
