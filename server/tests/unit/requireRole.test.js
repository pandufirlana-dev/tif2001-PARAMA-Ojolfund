const requireRole = require('../../src/middlewares/requireRole');
const { createRes } = require('../helpers/mockRes');

describe('middleware requireRole', () => {
  const guard = requireRole('admin');

  test('role admin → lanjut (next dipanggil)', () => {
    const res = createRes();
    const next = jest.fn();
    guard({ user: { id: 'u1', role: 'admin' } }, res, next);
    expect(next).toHaveBeenCalledTimes(1);
    expect(res.status).not.toHaveBeenCalled();
  });

  test('role user → 403', () => {
    const res = createRes();
    const next = jest.fn();
    guard({ user: { id: 'u1', role: 'user' } }, res, next);
    expect(res.status).toHaveBeenCalledWith(403);
    expect(next).not.toHaveBeenCalled();
  });

  test('tanpa req.user (verifyToken terlewat) → 401', () => {
    const res = createRes();
    const next = jest.fn();
    guard({}, res, next);
    expect(res.status).toHaveBeenCalledWith(401);
    expect(next).not.toHaveBeenCalled();
  });

  test('mendukung beberapa role', () => {
    const next = jest.fn();
    requireRole('admin', 'user')({ user: { role: 'user' } }, createRes(), next);
    expect(next).toHaveBeenCalledTimes(1);
  });
});
