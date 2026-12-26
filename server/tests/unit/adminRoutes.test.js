jest.mock('../../src/config/db', () => ({ query: jest.fn() }));

const express = require('express');
const request = require('supertest');
const pool = require('../../src/config/db');
const adminRoutes = require('../../src/routes/adminRoutes');
const { generateToken } = require('../../src/utils/token');

const app = express().use('/admin', adminRoutes);
const tokenFor = (role) => `Bearer ${generateToken({ id: 'u1', role })}`;

describe('GET /admin/users (RBAC)', () => {
  test('tanpa token → 401', async () => {
    const res = await request(app).get('/admin/users');
    expect(res.status).toBe(401);
  });

  test('role user → 403', async () => {
    const res = await request(app).get('/admin/users').set('Authorization', tokenFor('user'));
    expect(res.status).toBe(403);
    expect(pool.query).not.toHaveBeenCalled();
  });

  test('role admin → 200 tanpa kolom password', async () => {
    pool.query.mockResolvedValueOnce({
      rows: [{ id: 'u1', name: 'A', email: 'a@b.c', role: 'user' }],
    });
    const res = await request(app).get('/admin/users').set('Authorization', tokenFor('admin'));
    expect(res.status).toBe(200);
    expect(res.body.data[0]).not.toHaveProperty('password');
    expect(pool.query.mock.calls[0][0]).not.toMatch(/password/i);
  });
});
