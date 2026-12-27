const express = require('express');
const verifyToken = require('../middlewares/verifyToken');
const { mountCrud } = require('../utils/resource');
const vehicle = require('../controllers/vehicleController');
const shift = require('../controllers/shiftController');
const plan = require('../controllers/planController');
const report = require('../controllers/reportController');

const router = express.Router();

// Setiap sumber daya mendapat router sendiri yang wajib JWT; dipasang di /api/v1.
const resource = (path, crud, setup) => {
  const sub = express.Router();
  sub.use(verifyToken);
  if (setup) setup(sub);
  router.use(path, mountCrud(sub, crud));
};

resource('/vehicles', vehicle.vehicles);
resource('/service-reminders', vehicle.serviceReminders);
resource('/fuel-logs', vehicle.fuelLogs);
resource('/shifts', shift.shifts, (sub) => {
  sub.get('/active', shift.getActive); // sebelum '/:id'
  sub.post('/:id/pause', shift.pause);
  sub.post('/:id/resume', shift.resume);
  sub.post('/:id/finish', shift.finish);
});
resource('/envelopes', plan.envelopes);
resource('/bills', plan.bills);

router.get('/plan', verifyToken, plan.getPlan);
router.put('/plan', verifyToken, plan.putPlan);
router.get('/savings', verifyToken, plan.listSavings);
router.post('/savings', verifyToken, plan.addSaving);
router.get('/reports', verifyToken, report.getReport);

module.exports = router;
