const express = require('express');
const verifyToken = require('../middlewares/verifyToken');
const { mountCrud } = require('../utils/resource');
const vehicle = require('../controllers/vehicleController');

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

module.exports = router;
