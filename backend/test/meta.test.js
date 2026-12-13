import { describe, it, expect, vi, afterEach } from 'vitest';
import request from 'supertest';
import crypto from 'node:crypto';
import { makeApp, headers } from './helpers.js';
import { loadConfig } from '../src/config.js';
import { createWhatsappService } from '../src/services/whatsapp.js';
import { checkMeta } from '../src/services/metaCheck.js';
import { digitsOnly, phoneVariants } from '../src/phone.js';

const realConfig = (extra = {}) =>
  loadConfig({
    APP_API_KEY: 'k', GEMINI_MODE: 'mock', WHATSAPP_MODE: 'real', WHATSAPP_TOKEN: 'tok', WHATSAPP_PHONE_NUMBER_ID: '1234567890',
    WHATSAPP_APP_SECRET: 'secret', WHATSAPP_VERIFY_TOKEN: 'verify-me', ...extra,
  });

afterEach(() => vi.unstubAllGlobals());

describe('phone helpers', () => {
  it('keeps digits only', () => expect(digitsOnly('+52 (664) 123-4567')).toBe('526641234567'));
  it('treats the two Mexican forms as the same person', () => {
    expect(phoneVariants('+526641234567')).toEqual(['526641234567', '5216641234567']);
    expect(phoneVariants('5216641234567')).toEqual(['5216641234567', '526641234567']);
  });
  it('leaves other countries alone', () => expect(phoneVariants('+14155550123')).toEqual(['14155550123']));
  it('returns nothing for empty input', () => expect(phoneVariants('')).toEqual([]));
});

describe('real mode request to Meta', () => {
  const stub = (response) => {
    const fetchMock = vi.fn(async () => response);
    vi.stubGlobal('fetch', fetchMock);
    return fetchMock;
  };
  const ok = { ok: true, json: async () => ({ messages: [{ id: 'wamid.X' }] }) };

  it('uses the configured API version and sends digits only', async () => {
    const f = stub(ok);
    await createWhatsappService(realConfig()).sendText('+52 664 123 4567', 'hola');
    const [url, init] = f.mock.calls[0];
    expect(url).toBe('https://graph.facebook.com/v26.0/1234567890/messages');
    expect(init.headers.Authorization).toBe('Bearer tok');
    expect(JSON.parse(init.body)).toMatchObject({ messaging_product: 'whatsapp', to: '526641234567', type: 'text' });
  });

  it('can be pinned to another version', async () => {
    const f = stub(ok);
    await createWhatsappService(realConfig({ WHATSAPP_API_VERSION: 'v25.0' })).sendText('5216641234567', 'hola');
    expect(f.mock.calls[0][0]).toContain('/v25.0/');
  });

  it('sends the reminder template with title and time', async () => {
    const f = stub(ok);
    await createWhatsappService(realConfig()).sendReminder('+526641234567', 'Pagar la renta', '9:00 a. m.');
    expect(JSON.parse(f.mock.calls[0][1].body).template).toEqual({
      name: 'recordatorio_avisame', language: { code: 'es_MX' },
      components: [{ type: 'body', parameters: [{ type: 'text', text: 'Pagar la renta' }, { type: 'text', text: '9:00 a. m.' }] }],
    });
  });

  it('sends the authentication code in the body and the copy-code button', async () => {
    const f = stub(ok);
    await createWhatsappService(realConfig()).sendVerification('+526641234567', '482913');
    const t = JSON.parse(f.mock.calls[0][1].body).template;
    expect(t.name).toBe('codigo_avisame');
    expect(t.components).toEqual([
      { type: 'body', parameters: [{ type: 'text', text: '482913' }] },
      { type: 'button', sub_type: 'url', index: '0', parameters: [{ type: 'text', text: '482913' }] },
    ]);
  });

  it("keeps Meta's error code", async () => {
    stub({ ok: false, json: async () => ({ error: { message: 'Recipient phone number not in allowed list', code: 131030 } }) });
    await expect(createWhatsappService(realConfig()).sendText('526641234567', 'x')).rejects.toMatchObject({ code: 131030 });
  });
});

describe('webhook with Meta phone formats', () => {
  const incoming = (from, text) => ({ entry: [{ changes: [{ value: { messages: [{ from, type: 'text', text: { body: text } }] } }] }] });

  it('finds the device when Meta reports 521… and the app saved +52…', async () => {
    const { app, db } = makeApp();
    await request(app).post('/whatsapp/verify/start').set(headers).send({ phone: '+526641234567' });
    await request(app).post('/whatsapp/verify/check').set(headers).send({ phone: '+526641234567', code: '123456' });
    await request(app).post('/reminders').set(headers).send({ id: 'r1', title: 'Pagar', dueAt: Date.now() + 3600000, sends: [Date.now() + 1000] });

    await request(app).post('/webhook').send(incoming('5216641234567', 'Listo')).expect(200);
    expect(db.prepare("SELECT status FROM reminders WHERE id = 'r1'").get().status).toBe('COMPLETADO');
  });

  it('BAJA opts the right device out', async () => {
    const { app, db } = makeApp();
    await request(app).post('/whatsapp/verify/start').set(headers).send({ phone: '5216641234567' });
    await request(app).post('/whatsapp/verify/check').set(headers).send({ phone: '5216641234567', code: '123456' });
    await request(app).post('/webhook').send(incoming('526641234567', 'BAJA')).expect(200);
    expect(db.prepare('SELECT opted_out FROM devices').get().opted_out).toBe(1);
  });

  it('ignores unknown senders', async () => {
    const { app, db } = makeApp();
    await request(app).post('/whatsapp/verify/start').set(headers).send({ phone: '+526641234567' });
    await request(app).post('/whatsapp/verify/check').set(headers).send({ phone: '+526641234567', code: '123456' });
    await request(app).post('/webhook').send(incoming('5210000000000', 'BAJA')).expect(200);
    expect(db.prepare('SELECT COUNT(*) n FROM devices WHERE opted_out = 1').get().n).toBe(0);
  });

  it('real mode still rejects a bad signature and accepts a good one', async () => {
    const { app } = makeApp({ WHATSAPP_MODE: 'real', WHATSAPP_TOKEN: 't', WHATSAPP_PHONE_NUMBER_ID: '1', WHATSAPP_APP_SECRET: 'app-secret', WHATSAPP_VERIFY_TOKEN: 'v' });
    const body = JSON.stringify(incoming('5210000000000', 'hola'));
    const sig = 'sha256=' + crypto.createHmac('sha256', 'app-secret').update(body).digest('hex');
    await request(app).post('/webhook').set('Content-Type', 'application/json').set('X-Hub-Signature-256', 'sha256=bad').send(body).expect(401);
    await request(app).post('/webhook').set('Content-Type', 'application/json').set('X-Hub-Signature-256', sig).send(body).expect(200);
  });
});

describe('meta check', () => {
  const fakeFetch = (routes) => async (url) => {
    const hit = Object.entries(routes).find(([frag]) => url.includes(frag));
    const r = hit ? hit[1] : { ok: false, status: 404, body: { error: { message: 'not found' } } };
    return { ok: r.ok, json: async () => r.body };
  };
  const phoneOk = { ok: true, body: { display_phone_number: '+1 555 000 1111', verified_name: 'Avisame', quality_rating: 'GREEN' } };
  const tpl = (name, status, category, language = 'es_MX') => ({ name, status, category, language });

  it('reports everything OK when the setup is complete', async () => {
    const cfg = realConfig({ WHATSAPP_WABA_ID: '999' });
    const r = await checkMeta(cfg, {
      fetchImpl: fakeFetch({
        '/1234567890?': phoneOk,
        '/999/message_templates': { ok: true, body: { data: [tpl('recordatorio_avisame', 'APPROVED', 'UTILITY'), tpl('codigo_avisame', 'APPROVED', 'AUTHENTICATION')] } },
      }),
    });
    expect(r.filter((x) => x.status !== 'ok')).toEqual([]);
  });

  it('flags missing keys without calling Meta', async () => {
    const fetchImpl = vi.fn();
    const cfg = loadConfig({ APP_API_KEY: 'k', GEMINI_MODE: 'mock', WHATSAPP_MODE: 'mock' });
    const r = await checkMeta(cfg, { fetchImpl });
    expect(fetchImpl).not.toHaveBeenCalled();
    expect(r.filter((x) => x.status === 'fail').map((x) => x.label)).toContain('WHATSAPP_TOKEN');
    expect(r.find((x) => x.label === 'WHATSAPP_MODE').status).toBe('warn');
  });

  it('explains an expired token', async () => {
    const r = await checkMeta(realConfig(), { fetchImpl: fakeFetch({ '/1234567890?': { ok: false, body: { error: { message: 'Session has expired', code: 190 } } } }) });
    const f = r.find((x) => x.label === 'Numero de WhatsApp');
    expect(f.status).toBe('fail');
    expect(f.detail).toMatch(/permanente/);
  });

  it('flags pending, rejected and missing templates', async () => {
    const cfg = realConfig({ WHATSAPP_WABA_ID: '999' });
    const r = await checkMeta(cfg, {
      fetchImpl: fakeFetch({
        '/1234567890?': phoneOk,
        '/999/message_templates': { ok: true, body: { data: [tpl('recordatorio_avisame', 'PENDING', 'UTILITY'), tpl('codigo_avisame', 'APPROVED', 'AUTHENTICATION', 'es')] } },
      }),
    });
    expect(r.find((x) => x.label === 'Plantilla recordatorio_avisame').status).toBe('warn');
    expect(r.find((x) => x.label === 'Plantilla codigo_avisame').detail).toMatch(/no en es_MX/);
  });

  it('never prints the token', async () => {
    const r = await checkMeta(realConfig(), { fetchImpl: fakeFetch({}) });
    expect(JSON.stringify(r)).not.toContain('tok"');
    expect(JSON.stringify(r)).not.toContain('secret');
  });
});
