const pool = require('../config/db');
const { makeCrud } = require('../utils/resource');
const { PAYMENT_METHODS } = require('../utils/transactionValidation');

const FUEL_TYPES = ['pertalite', 'pertamax', 'shell_super', 'lainnya'];

const vehicles = makeCrud({
  table: 'vehicles',
  order: 'created_at ASC',
  fields: [
    { name: 'name', type: 'text', required: true, max: 100 },
    { name: 'plate', type: 'text', max: 20 },
    { name: 'odometer_km', type: 'int', def: 0, max: 10000000 },
    { name: 'standard_km_per_l', type: 'num', min: 0.1, max: 100 },
    { name: 'manufacture_year', type: 'int', min: 1980, max: 2100 },
    { name: 'main_fuel', type: 'enum', values: FUEL_TYPES },
    { name: 'tank_capacity_l', type: 'num', min: 0.1, max: 100 },
    { name: 'is_primary', type: 'bool', def: false },
  ],
  // Hanya satu motor utama per user. shortcut: dua langkah tanpa transaksi, kegagalan di tengah
  // paling buruk meninggalkan dua motor utama; upgrade ke satu statement CTE bila perlu.
  after: async (row, userId) => {
    if (!row.is_primary) return;
    await pool.query(
      'UPDATE vehicles SET is_primary = FALSE WHERE user_id = $1 AND id <> $2 AND is_primary',
      [userId, row.id],
    );
  },
});

const serviceReminders = makeCrud({
  table: 'vehicle_service_reminders',
  order: 'due_date ASC NULLS LAST, created_at ASC',
  filters: ['vehicle_id'],
  fields: [
    { name: 'vehicle_id', type: 'ref', table: 'vehicles', required: true },
    { name: 'name', type: 'text', required: true, max: 100 },
    { name: 'component', type: 'text', max: 100 },
    { name: 'estimated_cost', type: 'int' },
    { name: 'interval_km', type: 'int', min: 1, max: 1000000 },
    { name: 'last_service_km', type: 'int', max: 10000000 },
    { name: 'due_date', type: 'date' },
    { name: 'notes', type: 'text', max: 500 },
  ],
});

const fuelLogs = makeCrud({
  table: 'fuel_logs',
  order: 'filled_at DESC, created_at DESC',
  filters: ['vehicle_id', 'transaction_id'],
  range: 'filled_at',
  fields: [
    { name: 'vehicle_id', type: 'ref', table: 'vehicles' },
    { name: 'transaction_id', type: 'ref', table: 'transactions' },
    { name: 'fuel_type', type: 'enum', values: FUEL_TYPES, required: true },
    { name: 'price_per_liter', type: 'int', min: 1, max: 1000000, required: true },
    { name: 'amount', type: 'int', min: 1, required: true },
    { name: 'odometer_km', type: 'int', max: 10000000 },
    { name: 'station', type: 'text', max: 100 },
    { name: 'payment_method', type: 'enum', values: PAYMENT_METHODS, def: 'tunai' },
    { name: 'notes', type: 'text', max: 500 },
    { name: 'filled_at', type: 'ts', now: true },
  ],
  // Liter diturunkan dari nominal dan harga per liter (server menyimpan data mentah saja).
  extra: (row) => ({ liters: Math.round((row.amount / row.price_per_liter) * 100) / 100 }),
});

module.exports = { vehicles, serviceReminders, fuelLogs, FUEL_TYPES };
