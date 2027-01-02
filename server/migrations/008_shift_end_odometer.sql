-- 008: odometer akhir shift (jarak tempuh per shift = akhir - awal). Aman dijalankan ulang.
ALTER TABLE shifts ADD COLUMN IF NOT EXISTS end_odometer_km INTEGER CHECK (end_odometer_km >= 0);

DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'shifts_odometer_order') THEN
    ALTER TABLE shifts ADD CONSTRAINT shifts_odometer_order
      CHECK (end_odometer_km IS NULL OR start_odometer_km IS NULL OR end_odometer_km >= start_odometer_km);
  END IF;
END $$;
