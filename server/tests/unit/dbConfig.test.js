jest.mock('pg', () => ({ Pool: jest.fn(() => ({ on: jest.fn() })) }));

const sslFor = (url) => {
  process.env.DATABASE_URL = url;
  let ssl;
  jest.isolateModules(() => {
    const { Pool } = require('pg');
    require('../../src/config/db');
    ssl = Pool.mock.calls[0][0].ssl;
  });
  return ssl;
};

describe('config/db ssl', () => {
  test('localhost → tanpa SSL', () => {
    expect(sslFor('postgresql://u:p@localhost:5432/ojol')).toBe(false);
    expect(sslFor('postgresql://u:p@127.0.0.1:5432/ojol')).toBe(false);
  });

  test('host cloud (Supabase) → SSL tetap aktif', () => {
    expect(sslFor('postgresql://u:p@db.abc.supabase.co:5432/postgres')).toEqual({
      rejectUnauthorized: false,
    });
  });

  test('kata localhost di password → tetap SSL', () => {
    expect(sslFor('postgresql://u:localhost@db.example.com:5432/x')).toEqual({
      rejectUnauthorized: false,
    });
  });
});
