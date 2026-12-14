import { describe, it, expect, vi, afterEach } from 'vitest';
import request from 'supertest';
import { makeApp, headers, DEVICE } from './helpers.js';
import { runSender } from '../src/jobs/sender.js';
import { createUpdateHandler, startTelegramPolling } from '../src/services/telegramBot.js';
import { createTelegramService } from '../src/services/telegram.js';
import { checkTelegram } from '../src/services/telegramCheck.js';
import { loadConfig } from '../src/config.js';

const CHAT = '777000111';
const OTHER_DEVICE = '99999999-8888-7777-6666-555555555555';
const REAL_TOKEN = '123456789:AAabcdefghijklmnopqrstuvwxyz_0123456';

function fakeTelegram() {
  return {
    mode: 'mock',
    getBotUsername: vi.fn().mockResolvedValue('AvisameBot'),
    sendReminder: vi.fn().mockResolvedValue({ message_id: 'r1' }),
    sendText: vi.fn().mockResolvedValue({ message_id: 't1' }),
  };
}

const post = (app, path, body, h = headers) => request(app).post(path).set(h).send(body);
const msg = (text, chat = CHAT, extra = {}) => ({ update_id: 1, message: { chat: { id: Number(chat), type: 'private' }, from: { username: 'jesus' }, text, ...extra } });

/** App + a bot handler wired to the same db and fake service. */
function setup(overrides = {}) {
  const tg = fakeTelegram();
  const ctx = makeApp(overrides, { telegram: tg });
  const handle = createUpdateHandler({ db: ctx.db, telegramService: tg });
  return { ...ctx, tg, handle };
}

/** Link the test device the way a person does: ask the app for a link, then press Start in Telegram. */
async function connect({ app, handle }, chat = CHAT, deviceHeaders = headers) {
  const start = await post(app, '/telegram/link/start', {}, deviceHeaders);
  await handle(msg(`/start ${start.body.code}`, chat));
  return start;
}

describe('linking a device to Telegram', () => {
  it('link/start returns a t.me link with a one-time code', async () => {
    const { app, db } = setup();
    const r = await post(app, '/telegram/link/start', {});
    expect(r.status).toBe(200);
    expect(r.body.botUsername).toBe('AvisameBot');
    expect(r.body.code).toMatch(/^[\w-]{12}$/);
    expect(r.body.url).toBe(`https://t.me/AvisameBot?start=${r.body.code}`);
    expect(db.prepare('SELECT device_id FROM telegram_links WHERE code = ?').get(r.body.code).device_id).toBe(DEVICE);
  });

  it('pressing Start with the code links the chat and the app sees it', async () => {
    const ctx = setup();
    const before = await request(ctx.app).get('/telegram/link/status').set(headers);
    expect(before.body).toEqual({ linked: false });

    await connect(ctx);
    const after = await request(ctx.app).get('/telegram/link/status').set(headers);
    expect(after.body).toEqual({ linked: true, username: '@jesus' });
    expect(ctx.db.prepare('SELECT chat_id, verified, opted_out FROM devices WHERE device_id = ?').get(DEVICE)).toEqual({ chat_id: CHAT, verified: 1, opted_out: 0 });
    expect(ctx.tg.sendText).toHaveBeenCalledWith(CHAT, expect.stringContaining('quedó conectado'));
    expect(ctx.db.prepare('SELECT COUNT(*) AS n FROM telegram_links').get().n).toBe(0); // code is single use
  });

  it('a code cannot be used twice', async () => {
    const ctx = setup();
    const start = await connect(ctx);
    await ctx.handle(msg(`/start ${start.body.code}`, '555'));
    expect(ctx.tg.sendText).toHaveBeenLastCalledWith('555', expect.stringContaining('venció'));
  });

  it('an expired or unknown code does not link', async () => {
    const ctx = setup();
    const start = await post(ctx.app, '/telegram/link/start', {});
    ctx.db.prepare('UPDATE telegram_links SET expires_at = ?').run(Date.now() - 1000);
    await ctx.handle(msg(`/start ${start.body.code}`));
    await ctx.handle(msg('/start nope'));
    expect(ctx.tg.sendText).toHaveBeenCalledTimes(2);
    for (const call of ctx.tg.sendText.mock.calls) expect(call[1]).toContain('venció');
    expect((await request(ctx.app).get('/telegram/link/status').set(headers)).body.linked).toBe(false);
  });

  it('plain /start explains how to connect', async () => {
    const ctx = setup();
    await ctx.handle(msg('/start'));
    expect(ctx.tg.sendText).toHaveBeenCalledWith(CHAT, expect.stringContaining('Perfil → Telegram'));
  });

  it('linking the same chat from a new install releases the old device', async () => {
    const ctx = setup();
    await connect(ctx);
    const other = { ...headers, 'X-Device-Id': OTHER_DEVICE };
    await connect(ctx, CHAT, other);
    expect((await request(ctx.app).get('/telegram/link/status').set(headers)).body.linked).toBe(false);
    expect((await request(ctx.app).get('/telegram/link/status').set(other)).body.linked).toBe(true);
  });

  it('linking again after BAJA turns messages back on', async () => {
    const ctx = setup();
    await connect(ctx);
    await ctx.handle(msg('BAJA'));
    expect(ctx.db.prepare('SELECT opted_out FROM devices WHERE device_id = ?').get(DEVICE).opted_out).toBe(1);
    await connect(ctx);
    expect(ctx.db.prepare('SELECT opted_out FROM devices WHERE device_id = ?').get(DEVICE).opted_out).toBe(0);
  });

  it('answers 502 when Telegram cannot be reached', async () => {
    const tg = fakeTelegram();
    tg.getBotUsername.mockRejectedValue(new Error('down'));
    vi.spyOn(console, 'error').mockImplementation(() => {});
    const { app } = makeApp({}, { telegram: tg });
    const r = await post(app, '/telegram/link/start', {});
    expect(r.status).toBe(502);
    expect(r.body.error).toBe('TELEGRAM_API_ERROR');
  });

  it('mock mode: a pending link counts as confirmed so the flow works offline', async () => {
    const { app } = makeApp(); // real mock service, no fake
    await post(app, '/telegram/link/start', {});
    const r = await request(app).get('/telegram/link/status').set(headers);
    expect(r.body).toEqual({ linked: true, username: '@mock_user' });
  });

  it('DELETE /telegram disconnects the chat', async () => {
    const ctx = setup();
    await connect(ctx);
    const r = await request(ctx.app).delete('/telegram').set(headers);
    expect(r.status).toBe(200);
    expect((await request(ctx.app).get('/telegram/link/status').set(headers)).body.linked).toBe(false);
    expect(ctx.db.prepare('SELECT chat_id FROM devices WHERE device_id = ?').get(DEVICE)?.chat_id ?? null).toBeNull();
  });

  it('requires the app key', async () => {
    const { app } = setup();
    expect((await request(app).post('/telegram/link/start').send({})).status).toBe(401);
  });
});

describe('/reminders', () => {
  const body = (over = {}) => ({ id: 'r-1', title: 'Pagar la renta', dueAt: 2_000_000, sends: [1_000_000, 1_500_000], ...over });

  it('POST stores the reminder and its pending sends', async () => {
    const { app, db } = setup();
    const r = await post(app, '/reminders', body());
    expect(r.status).toBe(200);
    expect(db.prepare('SELECT COUNT(*) AS n FROM sends WHERE reminder_id = ?').get('r-1').n).toBe(2);
  });

  it('PUT replaces the pending sends', async () => {
    const { app, db } = setup();
    await post(app, '/reminders', body());
    const r = await request(app).put('/reminders/r-1').set(headers).send(body({ sends: [1_800_000] }));
    expect(r.status).toBe(200);
    expect(db.prepare('SELECT send_at FROM sends WHERE reminder_id = ?').all('r-1')).toEqual([{ send_at: 1_800_000 }]);
  });

  it('DELETE cancels the sends', async () => {
    const { app, db } = setup();
    await post(app, '/reminders', body());
    await request(app).delete('/reminders/r-1').set(headers);
    expect(db.prepare('SELECT COUNT(*) AS n FROM sends').get().n).toBe(0);
  });

  it('rejects an invalid body', async () => {
    const { app } = setup();
    expect((await post(app, '/reminders', { id: 'r-1', title: '', dueAt: 'x', sends: 'no' })).status).toBe(400);
  });

  it('does not let another device overwrite or delete a reminder', async () => {
    const { app, db } = setup();
    await post(app, '/reminders', body());
    const other = { ...headers, 'X-Device-Id': OTHER_DEVICE };
    expect((await request(app).put('/reminders/r-1').set(other).send(body())).status).toBe(403);
    expect((await request(app).delete('/reminders/r-1').set(other)).status).toBe(403);
    expect(db.prepare('SELECT device_id FROM reminders WHERE id = ?').get('r-1').device_id).toBe(DEVICE);
  });

  it('GET /reminders/status returns the status of own reminders', async () => {
    const { app, db } = setup();
    await post(app, '/reminders', body());
    db.prepare(`UPDATE reminders SET status = 'COMPLETADO' WHERE id = 'r-1'`).run();
    const r = await request(app).get('/reminders/status?ids=r-1,nope').set(headers);
    expect(r.body).toEqual({ 'r-1': 'COMPLETADO' });
  });
});

describe('sender job', () => {
  async function ready() {
    const ctx = setup();
    await connect(ctx);
    await post(ctx.app, '/reminders', { id: 'r-1', title: 'Pagar la renta', dueAt: 5000, sends: [1000, 9_000_000_000_000] });
    return ctx;
  }

  it('sends only due sends to the linked chat and marks them ENVIADO', async () => {
    const { db, config, tg } = await ready();
    await runSender({ config, db, telegramService: tg, now: 2000 });
    expect(tg.sendReminder).toHaveBeenCalledTimes(1);
    expect(tg.sendReminder).toHaveBeenCalledWith(CHAT, 'Pagar la renta', expect.any(String));
    expect(db.prepare('SELECT state, message_id FROM sends ORDER BY send_at').all()).toEqual([
      { state: 'ENVIADO', message_id: 'r1' },
      { state: 'PENDIENTE', message_id: null },
    ]);
  });

  it('retries once after an error, then gives up', async () => {
    const { db, config, tg } = await ready();
    tg.sendReminder.mockRejectedValue(new Error('boom'));
    vi.spyOn(console, 'error').mockImplementation(() => {});
    for (let i = 0; i < 4; i++) await runSender({ config, db, telegramService: tg, now: 2000 });
    expect(tg.sendReminder).toHaveBeenCalledTimes(2);
    expect(db.prepare('SELECT state, attempts, error FROM sends ORDER BY send_at').get()).toEqual({ state: 'ERROR', attempts: 2, error: 'boom' });
  });

  it('sends nothing when the device opted out', async () => {
    const { db, config, tg } = await ready();
    db.prepare('UPDATE devices SET opted_out = 1').run();
    await runSender({ config, db, telegramService: tg, now: 2000 });
    expect(tg.sendReminder).not.toHaveBeenCalled();
    expect(db.prepare('SELECT state FROM sends ORDER BY send_at').get().state).toBe('CANCELADO');
  });

  it('sends nothing when no Telegram chat is linked', async () => {
    const { app, db, config, tg } = setup();
    await post(app, '/reminders', { id: 'r-1', title: 'x', dueAt: 5000, sends: [1000] });
    await runSender({ config, db, telegramService: tg, now: 2000 });
    expect(tg.sendReminder).not.toHaveBeenCalled();
  });
});

describe('bot replies', () => {
  async function ready() {
    const ctx = setup();
    await connect(ctx);
    await post(ctx.app, '/reminders', { id: 'r-1', title: 'Pagar la renta', dueAt: Date.now() + 3600_000, sends: [Date.now() + 1000] });
    ctx.tg.sendText.mockClear();
    return ctx;
  }

  it('"Listo" completes the closest reminder and cancels its sends', async () => {
    const { db, tg, handle } = await ready();
    await handle(msg('Listo'));
    const row = db.prepare('SELECT status, completed_at FROM reminders WHERE id = ?').get('r-1');
    expect(row.status).toBe('COMPLETADO');
    expect(row.completed_at).toBeTruthy();
    expect(db.prepare('SELECT COUNT(*) AS n FROM sends').get().n).toBe(0);
    expect(tg.sendText).toHaveBeenCalledWith(CHAT, '¡Listo! Lo marqué como hecho.');
  });

  it('"BAJA" opts the device out and confirms', async () => {
    const { db, tg, handle } = await ready();
    await handle(msg('BAJA'));
    expect(db.prepare('SELECT opted_out FROM devices WHERE device_id = ?').get(DEVICE).opted_out).toBe(1);
    expect(tg.sendText).toHaveBeenCalledOnce();
  });

  it('does not complete reminders after BAJA', async () => {
    const { db, handle } = await ready();
    await handle(msg('baja'));
    await handle(msg('listo'));
    expect(db.prepare('SELECT status FROM reminders WHERE id = ?').get('r-1').status).toBe('PENDIENTE');
  });

  it('ignores strangers, groups and non-text messages', async () => {
    const { db, tg, handle } = await ready();
    await handle(msg('listo', '424242')); // chat that never linked
    await handle({ update_id: 2, message: { chat: { id: Number(CHAT), type: 'group' }, text: 'listo' } });
    await handle({ update_id: 3, message: { chat: { id: Number(CHAT), type: 'private' }, sticker: {} } });
    await handle({ update_id: 4 });
    expect(tg.sendText).not.toHaveBeenCalled();
    expect(db.prepare('SELECT status FROM reminders WHERE id = ?').get('r-1').status).toBe('PENDIENTE');
  });
});

describe('long polling', () => {
  it('advances the offset past every update, even one that fails', async () => {
    const calls = [];
    let n = 0;
    const svc = {
      deleteWebhook: vi.fn().mockResolvedValue(true),
      getUpdates: vi.fn(async ({ offset }) => {
        calls.push(offset);
        if (n++ === 0) return [{ update_id: 10 }, { update_id: 11 }];
        await new Promise((r) => setTimeout(r, 5));
        return [];
      }),
    };
    const seen = [];
    const handleUpdate = async (u) => {
      seen.push(u.update_id);
      if (u.update_id === 10) throw new Error('bad update');
    };
    const log = { error: vi.fn() };
    const stop = startTelegramPolling({ telegramService: svc, handleUpdate, log });
    await vi.waitFor(() => expect(calls.length).toBeGreaterThanOrEqual(2));
    stop();
    expect(svc.deleteWebhook).toHaveBeenCalled();
    expect(seen).toEqual([10, 11]);
    expect(calls[0]).toBe(0);
    expect(calls[1]).toBe(12);
    expect(log.error).toHaveBeenCalledWith('[telegram] error handling update', 'bad update');
  });
});

describe('Telegram Bot API client (real mode)', () => {
  afterEach(() => vi.unstubAllGlobals());
  const config = loadConfig({ APP_API_KEY: 'k', TELEGRAM_MODE: 'real', TELEGRAM_BOT_TOKEN: REAL_TOKEN });

  it('sendReminder posts the text to the chat and returns the message id', async () => {
    const fetchMock = vi.fn().mockResolvedValue({ ok: true, json: async () => ({ ok: true, result: { message_id: 42 } }) });
    vi.stubGlobal('fetch', fetchMock);
    const r = await createTelegramService(config).sendReminder('123', 'Pagar la renta', '09:00 a. m.');
    expect(r).toEqual({ message_id: '42' });
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe(`https://api.telegram.org/bot${REAL_TOKEN}/sendMessage`);
    const sent = JSON.parse(init.body);
    expect(sent.chat_id).toBe('123');
    expect(sent.text).toContain('Pagar la renta');
    expect(sent.text).toContain('09:00 a. m.');
  });

  it('does not double the final dot when the time ends in "p.m."', async () => {
    const fetchMock = vi.fn().mockResolvedValue({ ok: true, json: async () => ({ ok: true, result: { message_id: 1 } }) });
    vi.stubGlobal('fetch', fetchMock);
    const svc = createTelegramService(config);
    await svc.sendReminder('1', 'Pagar la renta', '09:06 p.m.');
    await svc.sendReminder('1', 'Pagar la renta', '21:06');
    const texts = fetchMock.mock.calls.map(([, init]) => JSON.parse(init.body).text.split('\n')[0]);
    expect(texts).toEqual(['🔔 Recordatorio: Pagar la renta a las 09:06 p.m.', '🔔 Recordatorio: Pagar la renta a las 21:06.']);
  });

  it('keeps Telegram error code and description', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok: false, json: async () => ({ ok: false, error_code: 403, description: 'Forbidden: bot was blocked by the user' }) }));
    await expect(createTelegramService(config).sendText('1', 'x')).rejects.toMatchObject({ code: 403, message: expect.stringContaining('blocked') });
  });

  it('reads the bot username once and caches it', async () => {
    const fetchMock = vi.fn().mockResolvedValue({ ok: true, json: async () => ({ ok: true, result: { username: 'AvisameBot' } }) });
    vi.stubGlobal('fetch', fetchMock);
    const svc = createTelegramService(config);
    expect(await svc.getBotUsername()).toBe('AvisameBot');
    expect(await svc.getBotUsername()).toBe('AvisameBot');
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });
});

describe('config and telegram:check', () => {
  it('real mode needs a token that looks like BotFather\'s', () => {
    expect(() => loadConfig({ APP_API_KEY: 'k', TELEGRAM_MODE: 'real' })).toThrow(/TELEGRAM_BOT_TOKEN/);
    expect(() => loadConfig({ APP_API_KEY: 'k', TELEGRAM_MODE: 'real', TELEGRAM_BOT_TOKEN: 'abc' })).toThrow(/BotFather/);
    expect(loadConfig({ APP_API_KEY: 'k', TELEGRAM_MODE: 'real', TELEGRAM_BOT_TOKEN: REAL_TOKEN }).TELEGRAM_MODE).toBe('real');
  });

  const status = (results, label) => results.find((r) => r.label === label)?.status;

  it('reports a missing token', async () => {
    const r = await checkTelegram(loadConfig({ APP_API_KEY: 'k' }));
    expect(status(r, 'TELEGRAM_BOT_TOKEN')).toBe('fail');
    expect(status(r, 'TELEGRAM_MODE')).toBe('warn');
  });

  it('reports a working bot and a leftover webhook', async () => {
    const cfg = loadConfig({ APP_API_KEY: 'k', TELEGRAM_MODE: 'real', TELEGRAM_BOT_TOKEN: REAL_TOKEN });
    const svc = {
      getMe: async () => ({ username: 'AvisameBot', first_name: 'Avisame' }),
      getWebhookInfo: async () => ({ url: 'https://old.example.com/hook' }),
    };
    const r = await checkTelegram(cfg, svc);
    expect(status(r, 'Conexion con Telegram')).toBe('ok');
    expect(status(r, 'Webhook')).toBe('warn');
  });

  it('explains a rejected token', async () => {
    const cfg = loadConfig({ APP_API_KEY: 'k', TELEGRAM_MODE: 'real', TELEGRAM_BOT_TOKEN: REAL_TOKEN });
    const svc = { getMe: async () => { throw Object.assign(new Error('Unauthorized'), { code: 401 }); } };
    const r = await checkTelegram(cfg, svc);
    expect(status(r, 'Conexion con Telegram')).toBe('fail');
  });
});
