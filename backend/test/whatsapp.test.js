import { describe, it, expect, vi } from 'vitest';
import crypto from 'node:crypto';
import request from 'supertest';
import { makeApp, headers, DEVICE } from './helpers.js';
import { runSender } from '../src/jobs/sender.js';

const PHONE = '5216641234567';
const OTHER_DEVICE = '99999999-8888-7777-6666-555555555555';

function fakeWhatsapp() {
  return {
    sendVerification: vi.fn().mockResolvedValue({ message_id: 'v1' }),
    sendReminder: vi.fn().mockResolvedValue({ message_id: 'r1' }),
    sendText: vi.fn().mockResolvedValue({ message_id: 't1' }),
  };
}

const post = (app, path, body, h = headers) => request(app).post(path).set(h).send(body);

async function connect(app, phone = PHONE) {
  await post(app, '/whatsapp/verify/start', { phone });
  return post(app, '/whatsapp/verify/check', { phone, code: '123456' });
}

describe('WhatsApp verification (mock mode)', () => {
  it('accepts 123456 and marks the device as verified', async () => {
    const wa = fakeWhatsapp();
    const { app, db } = makeApp({}, { whatsapp: wa });
    const start = await post(app, '/whatsapp/verify/start', { phone: PHONE });
    expect(start.status).toBe(200);
    expect(wa.sendVerification).toHaveBeenCalledWith(PHONE, '123456');

    const check = await post(app, '/whatsapp/verify/check', { phone: PHONE, code: '123456' });
    expect(check.status).toBe(200);
    const device = db.prepare('SELECT phone, verified FROM devices WHERE device_id = ?').get(DEVICE);
    expect(device).toEqual({ phone: PHONE, verified: 1 });
  });

  it('rejects a wrong code and locks after 5 attempts', async () => {
    const { app } = makeApp({}, { whatsapp: fakeWhatsapp() });
    await post(app, '/whatsapp/verify/start', { phone: PHONE });
    for (let i = 0; i < 5; i++) {
      const r = await post(app, '/whatsapp/verify/check', { phone: PHONE, code: '000000' });
      expect(r.body.error).toBe('INVALID_CODE');
    }
    const locked = await post(app, '/whatsapp/verify/check', { phone: PHONE, code: '123456' });
    expect(locked.body.error).toBe('TOO_MANY_ATTEMPTS');
  });

  it('rejects an expired code', async () => {
    const { app, db } = makeApp({}, { whatsapp: fakeWhatsapp() });
    await post(app, '/whatsapp/verify/start', { phone: PHONE });
    db.prepare('UPDATE verifications SET expires_at = ?').run(Date.now() - 1000);
    const r = await post(app, '/whatsapp/verify/check', { phone: PHONE, code: '123456' });
    expect(r.body.error).toBe('CODE_EXPIRED');
  });

  it('DELETE /whatsapp disconnects the number', async () => {
    const { app, db } = makeApp({}, { whatsapp: fakeWhatsapp() });
    await connect(app);
    const r = await request(app).delete('/whatsapp').set(headers);
    expect(r.status).toBe(200);
    expect(db.prepare('SELECT * FROM devices WHERE device_id = ? AND phone IS NOT NULL').get(DEVICE)).toBeUndefined();
  });
});

describe('/reminders', () => {
  const body = (over = {}) => ({ id: 'r-1', title: 'Pagar la renta', dueAt: 2_000_000, sends: [1_000_000, 1_500_000], ...over });

  it('POST stores the reminder and its pending sends', async () => {
    const { app, db } = makeApp({}, { whatsapp: fakeWhatsapp() });
    const r = await post(app, '/reminders', body());
    expect(r.status).toBe(200);
    expect(db.prepare('SELECT COUNT(*) AS n FROM sends WHERE reminder_id = ?').get('r-1').n).toBe(2);
  });

  it('PUT replaces the pending sends', async () => {
    const { app, db } = makeApp({}, { whatsapp: fakeWhatsapp() });
    await post(app, '/reminders', body());
    const r = await request(app).put('/reminders/r-1').set(headers).send(body({ sends: [1_800_000] }));
    expect(r.status).toBe(200);
    const rows = db.prepare('SELECT send_at FROM sends WHERE reminder_id = ?').all('r-1');
    expect(rows).toEqual([{ send_at: 1_800_000 }]);
  });

  it('DELETE cancels the sends', async () => {
    const { app, db } = makeApp({}, { whatsapp: fakeWhatsapp() });
    await post(app, '/reminders', body());
    await request(app).delete('/reminders/r-1').set(headers);
    expect(db.prepare('SELECT COUNT(*) AS n FROM sends').get().n).toBe(0);
  });

  it('rejects an invalid body', async () => {
    const { app } = makeApp({}, { whatsapp: fakeWhatsapp() });
    const r = await post(app, '/reminders', { id: 'r-1', title: '', dueAt: 'x', sends: 'no' });
    expect(r.status).toBe(400);
  });

  it("does not let another device overwrite or delete a reminder", async () => {
    const { app, db } = makeApp({}, { whatsapp: fakeWhatsapp() });
    await post(app, '/reminders', body());
    const other = { ...headers, 'X-Device-Id': OTHER_DEVICE };
    expect((await request(app).put('/reminders/r-1').set(other).send(body())).status).toBe(403);
    expect((await request(app).delete('/reminders/r-1').set(other)).status).toBe(403);
    expect(db.prepare('SELECT device_id FROM reminders WHERE id = ?').get('r-1').device_id).toBe(DEVICE);
  });

  it('GET /reminders/status returns the status of own reminders', async () => {
    const { app, db } = makeApp({}, { whatsapp: fakeWhatsapp() });
    await post(app, '/reminders', body());
    db.prepare(`UPDATE reminders SET status = 'COMPLETADO' WHERE id = 'r-1'`).run();
    const r = await request(app).get('/reminders/status?ids=r-1,nope').set(headers);
    expect(r.body).toEqual({ 'r-1': 'COMPLETADO' });
  });
});

describe('sender job', () => {
  async function setup() {
    const wa = fakeWhatsapp();
    const ctx = makeApp({}, { whatsapp: wa });
    await connect(ctx.app);
    await post(ctx.app, '/reminders', { id: 'r-1', title: 'Pagar la renta', dueAt: 5000, sends: [1000, 9_000_000_000_000] });
    return { ...ctx, wa };
  }

  it('sends only due sends and marks them ENVIADO', async () => {
    const { db, config, wa } = await setup();
    await runSender({ config, db, whatsappService: wa, now: 2000 });
    expect(wa.sendReminder).toHaveBeenCalledTimes(1);
    const states = db.prepare('SELECT state FROM sends ORDER BY send_at').all().map((r) => r.state);
    expect(states).toEqual(['ENVIADO', 'PENDIENTE']);
  });

  it('retries once after an error, then gives up', async () => {
    const { db, config, wa } = await setup();
    wa.sendReminder.mockRejectedValue(new Error('boom'));
    vi.spyOn(console, 'error').mockImplementation(() => {});
    for (let i = 0; i < 4; i++) await runSender({ config, db, whatsappService: wa, now: 2000 });
    expect(wa.sendReminder).toHaveBeenCalledTimes(2);
    expect(db.prepare('SELECT state, attempts, error FROM sends ORDER BY send_at').get()).toEqual({
      state: 'ERROR',
      attempts: 2,
      error: 'boom',
    });
  });

  it('sends nothing when the device opted out', async () => {
    const { db, config, wa } = await setup();
    db.prepare('UPDATE devices SET opted_out = 1').run();
    await runSender({ config, db, whatsappService: wa, now: 2000 });
    expect(wa.sendReminder).not.toHaveBeenCalled();
    expect(db.prepare('SELECT state FROM sends ORDER BY send_at').get().state).toBe('CANCELADO');
  });

  it('sends nothing when the number is not verified', async () => {
    const wa = fakeWhatsapp();
    const { app, db, config } = makeApp({}, { whatsapp: wa });
    await post(app, '/reminders', { id: 'r-1', title: 'x', dueAt: 5000, sends: [1000] });
    await runSender({ config, db, whatsappService: wa, now: 2000 });
    expect(wa.sendReminder).not.toHaveBeenCalled();
  });
});

describe('webhook', () => {
  const incoming = (text) => ({
    entry: [{ changes: [{ value: { messages: [{ from: PHONE, type: 'text', text: { body: text } }] } }] }],
  });

  async function setup(overrides = {}) {
    const wa = fakeWhatsapp();
    const ctx = makeApp(overrides, { whatsapp: wa });
    await connect(ctx.app);
    await post(ctx.app, '/reminders', { id: 'r-1', title: 'Pagar la renta', dueAt: Date.now() + 3600_000, sends: [Date.now() + 1000] });
    return { ...ctx, wa };
  }

  it('GET verifies the Meta token', async () => {
    const { app } = makeApp();
    const ok = await request(app).get('/webhook?hub.mode=subscribe&hub.verify_token=verify-me&hub.challenge=abc');
    expect(ok.status).toBe(200);
    expect(ok.text).toBe('abc');
    const bad = await request(app).get('/webhook?hub.mode=subscribe&hub.verify_token=nope&hub.challenge=abc');
    expect(bad.status).toBe(403);
  });

  it('"listo" completes the closest reminder and cancels its sends', async () => {
    const { app, db, wa } = await setup();
    const r = await request(app).post('/webhook').send(incoming('Listo'));
    expect(r.status).toBe(200);
    const row = db.prepare('SELECT status, completed_at FROM reminders WHERE id = ?').get('r-1');
    expect(row.status).toBe('COMPLETADO');
    expect(row.completed_at).toBeTruthy();
    expect(db.prepare('SELECT COUNT(*) AS n FROM sends').get().n).toBe(0);
    expect(wa.sendText).toHaveBeenCalledWith(PHONE, '¡Listo! Lo marqué como hecho.');
  });

  it('"BAJA" opts the device out and confirms', async () => {
    const { app, db, wa } = await setup();
    await request(app).post('/webhook').send(incoming('BAJA'));
    expect(db.prepare('SELECT opted_out FROM devices WHERE device_id = ?').get(DEVICE).opted_out).toBe(1);
    expect(wa.sendText).toHaveBeenCalledOnce();
  });

  describe('signature (real mode)', () => {
    const real = {
      WHATSAPP_MODE: 'real',
      WHATSAPP_TOKEN: 't',
      WHATSAPP_PHONE_NUMBER_ID: '1',
      WHATSAPP_APP_SECRET: 'app-secret',
      WHATSAPP_VERIFY_TOKEN: 'verify-me',
    };
    const sign = (raw) => 'sha256=' + crypto.createHmac('sha256', 'app-secret').update(raw).digest('hex');

    it('rejects a missing or wrong signature', async () => {
      const { app } = makeApp(real, { whatsapp: fakeWhatsapp() });
      const raw = JSON.stringify(incoming('listo'));
      const none = await request(app).post('/webhook').set('Content-Type', 'application/json').send(raw);
      expect(none.status).toBe(401);
      const wrong = await request(app)
        .post('/webhook')
        .set('Content-Type', 'application/json')
        .set('X-Hub-Signature-256', 'sha256=' + '0'.repeat(64))
        .send(raw);
      expect(wrong.status).toBe(401);
    });

    it('accepts a signature computed over the raw bytes, even with unusual formatting', async () => {
      const { app, db } = makeApp(real, { whatsapp: fakeWhatsapp() });
      db.prepare(`INSERT INTO devices (device_id, phone, verified, created_at) VALUES ('d1', ?, 1, 1)`).run(PHONE);
      db.prepare(`INSERT INTO reminders (id, device_id, title, due_at) VALUES ('r-1', 'd1', 'x', 1)`).run();
      db.prepare(`INSERT INTO sends (reminder_id, send_at) VALUES ('r-1', 1)`).run();
      // Pretty-printed with an escaped unicode char: JSON.stringify(req.body) would NOT match this.
      const raw = JSON.stringify(incoming('listo'), null, 2).replace('listo', 'listo\\u0020'.replace('\\u0020', ''));
      const res = await request(app)
        .post('/webhook')
        .set('Content-Type', 'application/json')
        .set('X-Hub-Signature-256', sign(raw))
        .send(raw);
      expect(res.status).toBe(200);
      expect(db.prepare('SELECT status FROM reminders WHERE id = ?').get('r-1').status).toBe('COMPLETADO');
    });
  });
});
