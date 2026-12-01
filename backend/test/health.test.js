import { describe, it, expect } from 'vitest';
import request from 'supertest';
import { makeApp, headers } from './helpers.js';

describe('health and auth', () => {
  it('GET /health responds ok without auth', async () => {
    const { app } = makeApp();
    const res = await request(app).get('/health');
    expect(res.status).toBe(200);
    expect(res.body).toEqual({ ok: true });
  });

  it('rejects requests without X-App-Key', async () => {
    const { app } = makeApp();
    const res = await request(app).post('/parse').send({});
    expect(res.status).toBe(401);
  });

  it('rejects requests without X-Device-Id', async () => {
    const { app } = makeApp();
    const res = await request(app).post('/parse').set('X-App-Key', headers['X-App-Key']).send({});
    expect(res.status).toBe(400);
  });
});
