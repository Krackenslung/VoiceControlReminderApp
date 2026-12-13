import { describe, it, expect } from 'vitest';
import request from 'supertest';
import { makeApp, headers } from './helpers.js';
import { createMemoryEvalStore } from '../src/services/evalStore.js';
import { weightedKappa } from '../src/services/report.js';

const created = (localId, reminderId, ai, final, extra = {}) => ({
  localId, reminderId, type: 'reminder_created', at: 1_800_000_000_000 + localId,
  payload: { inputMode: 'VOZ', originalText: '=cmd', aiSeverity: ai, finalSeverity: final, parseLatencyMs: 900, ...extra },
});
// Supertest connects from 127.0.0.1, which looks local. This header is what a tunnel/proxy adds to remote visitors.
const remote = { 'Cf-Connecting-Ip': '203.0.113.7' };
const admin = (pw = 'supersecret') => ({ Authorization: 'Basic ' + Buffer.from(`x:${pw}`).toString('base64') });

describe('POST /evaluation/events', () => {
  it('requires the app key', async () => {
    const { app } = makeApp({}, { evalStore: createMemoryEvalStore() });
    expect((await request(app).post('/evaluation/events').send({})).status).toBe(401);
  });

  it('returns 503 when no database is configured', async () => {
    const { app } = makeApp();
    const res = await request(app).post('/evaluation/events').set(headers).send({ events: [created(1, 'a', 'ALTA', 'ALTA')] });
    expect(res.status).toBe(503);
  });

  it('rejects malformed bodies', async () => {
    const { app } = makeApp({}, { evalStore: createMemoryEvalStore() });
    const res = await request(app).post('/evaluation/events').set(headers).send({ events: [{ type: 'x' }] });
    expect(res.status).toBe(400);
  });

  it('is idempotent when the app re-sends events', async () => {
    const store = createMemoryEvalStore();
    const { app } = makeApp({}, { evalStore: store });
    const body = { events: [created(1, 'a', 'ALTA', 'ALTA'), created(2, 'b', 'MEDIA', 'CRITICA')] };
    const first = await request(app).post('/evaluation/events').set(headers).send(body);
    const second = await request(app).post('/evaluation/events').set(headers).send(body);
    expect(first.body).toEqual({ received: 2, accepted: 2 });
    expect(second.body).toEqual({ received: 2, accepted: 0 });
    expect(await store.listEvents()).toHaveLength(2);
  });
});

describe('admin dashboard', () => {
  const setup = async () => {
    const store = createMemoryEvalStore();
    const { app } = makeApp({ ADMIN_PASSWORD: 'supersecret' }, { evalStore: store });
    await request(app).post('/evaluation/events').set(headers).send({
      events: [
        created(1, 'a', 'ALTA', 'ALTA'),
        created(2, 'b', 'BAJA', 'CRITICA'),
        created(3, 'c', '', '', { aiFailed: true }),
        { localId: 4, reminderId: 'a', type: 'reminder_completed', at: 1_800_000_009_000, payload: { via: 'alarma' } },
      ],
    });
    return app;
  };

  it('is hidden from remote visitors without ADMIN_PASSWORD', async () => {
    const { app } = makeApp({}, { evalStore: createMemoryEvalStore() });
    expect((await request(app).get('/admin/').set(remote)).status).toBe(404);
  });

  it('asks remote visitors for credentials and rejects a wrong password', async () => {
    const app = await setup();
    expect((await request(app).get('/admin/').set(remote)).status).toBe(401);
    expect((await request(app).get('/admin/').set(remote).set(admin('wrong-password'))).status).toBe(401);
    expect((await request(app).get('/admin/').set(remote).set(admin())).status).toBe(200);
  });

  it('needs no password from this same computer', async () => {
    const app = await setup();
    expect((await request(app).get('/admin/')).status).toBe(200);
    expect((await request(app).get('/admin/api/summary')).status).toBe(200);
    // also when no ADMIN_PASSWORD is configured at all
    const { app: app2 } = makeApp({}, { evalStore: createMemoryEvalStore() });
    expect((await request(app2).get('/admin/')).status).toBe(200);
  });

  it.each([
    ['X-Forwarded-For', '203.0.113.7'],
    ['X-Real-Ip', '203.0.113.7'],
    ['Cf-Ray', 'abc123'],
    ['Forwarded', 'for=203.0.113.7'],
  ])('a tunnel/proxy request (%s) still needs the password', async (header, value) => {
    const app = await setup();
    expect((await request(app).get('/admin/').set(header, value)).status).toBe(401);
  });

  it('rejects a foreign Host header (DNS rebinding) even from loopback', async () => {
    const app = await setup();
    expect((await request(app).get('/admin/').set('Host', 'evil.example.com')).status).toBe(401);
    expect((await request(app).get('/admin/').set('Host', 'localhost:3000')).status).toBe(200);
  });

  it('can turn the local shortcut off', async () => {
    const store = createMemoryEvalStore();
    const { app } = makeApp({ ADMIN_PASSWORD: 'supersecret', ADMIN_LOCAL_NO_AUTH: 'false' }, { evalStore: store });
    expect((await request(app).get('/admin/')).status).toBe(401);
    expect((await request(app).get('/admin/').set(admin())).status).toBe(200);
  });

  it('summarizes paired ratings and ignores AI failures', async () => {
    const app = await setup();
    const { summary } = (await request(app).get('/admin/api/summary').set(admin())).body;
    expect(summary).toMatchObject({ reminders: 3, paired: 2, aiErrors: 1, devices: 1 });
    expect(summary.exactAgreement).toBe(0.5);
    expect(summary.confusion[3][0]).toBe(1); // user CRITICA, AI BAJA
    expect(summary.completedVia).toEqual({ alarma: 1 });
  });

  it('exports CSV and neutralizes formulas', async () => {
    const app = await setup();
    const res = await request(app).get('/admin/export/recordatorios.csv').set(remote).set(admin());
    expect(res.status).toBe(200);
    expect(res.text).toContain("'=cmd");
    expect(res.text.split('\n')[0]).toContain('ai_severity_num');
  });
});

describe('weightedKappa', () => {
  it('is 1 for perfect agreement and 0 or less for opposite ratings', () => {
    expect(weightedKappa([[0, 0], [1, 1], [2, 2], [3, 3]], 'quadratic')).toBeCloseTo(1);
    expect(weightedKappa([[0, 3], [3, 0], [1, 2], [2, 1]], 'linear')).toBeLessThan(0);
  });
  it('matches the hand-computed value for a known case', () => {
    // observed disagreement 2/3, expected 7/3 (linear weights) => 1 - (2/3)/(7/3) = 5/7
    const pairs = [[0, 0], [1, 1], [2, 1], [3, 3], [3, 2], [2, 2]];
    expect(weightedKappa(pairs, 'linear')).toBeCloseTo(5 / 7, 6);
  });
  it('is null when undefined', () => {
    expect(weightedKappa([])).toBeNull();
    expect(weightedKappa([[1, 1], [1, 1]])).toBeNull();
  });
});
