import { describe, it, expect, vi } from 'vitest';
import request from 'supertest';
import { makeApp, headers } from './helpers.js';
import { parseResultSchema } from '../src/services/parseSchema.js';
import { createParser, AiInvalidError, AiTimeoutError } from '../src/services/gemini.js';
import { loadConfig } from '../src/config.js';

const NOW = '2026-11-30T18:00:00-08:00'; // Monday, Tijuana (PST)
const TZ = 'America/Tijuana';

const post = (app, body) => request(app).post('/parse').set(headers).send(body);

const PHRASES = [
  ['Recuérdame pagar la renta mañana a las 9, es muy importante', { severity: 'CRITICA', dueAt: '2026-12-01T09:00:00-08:00' }],
  ['Recuérdame llamar al dentista el sábado a las 10', { severity: 'ALTA', dueAt: '2026-12-05T10:00:00-08:00' }],
  ['Recuérdame tomar la pastilla hoy a las 8 de la noche', { severity: 'CRITICA', dueAt: '2026-11-30T20:00:00-08:00' }],
  ['Recuérdame ver la serie mañana a las 7 de la tarde, si puedes', { severity: 'BAJA', dueAt: '2026-12-01T19:00:00-08:00' }],
  ['Recuérdame entregar la tarea el viernes a las 3', { severity: 'ALTA', dueAt: '2026-12-04T15:00:00-08:00' }],
  ['Recuérdame sacar la basura pasado mañana a las 7', { severity: 'MEDIA', dueAt: '2026-12-02T07:00:00-08:00' }],
  ['Recuérdame mandar el correo en 2 horas', { severity: 'MEDIA', dueAt: '2026-11-30T20:00:00-08:00' }],
  ['Recuérdame ir a la junta el lunes a las 9 y media', { severity: 'ALTA', dueAt: '2026-12-07T09:30:00-08:00' }],
  ['Recuérdame comprar leche hoy a las 6 de la tarde', { severity: 'BAJA', dueAt: '2026-11-30T18:00:00-08:00' }],
  ['Recuérdame renovar el trámite del pasaporte mañana a las 8 de la mañana', { severity: 'CRITICA', dueAt: '2026-12-01T08:00:00-08:00' }],
];

// Relative times are counted from NOW_EXACT (18:00:20) down to the second.
const NOW_EXACT = '2026-11-30T18:00:20-08:00';
const RELATIVE = [
  ['Recuérdame sacar la basura en un minuto', 'Sacar la basura', '2026-11-30T18:01:20-08:00'],
  ['recuerdame sacar la basura en 1 minuto', 'Sacar la basura', '2026-11-30T18:01:20-08:00'],
  ['Recuérdame llamar a Juan dentro de cinco minutos', 'Llamar a Juan', '2026-11-30T18:05:20-08:00'],
  ['Recuérdame tomar agua en 30 segundos', 'Tomar agua', '2026-11-30T18:00:50-08:00'],
  ['Recuérdame apagar la estufa en media hora', 'Apagar la estufa', '2026-11-30T18:30:20-08:00'],
  ['Recuérdame mandar el correo en una hora y media', 'Mandar el correo', '2026-11-30T19:30:20-08:00'],
  ['Recuérdame revisar el horno en 10 min', 'Revisar el horno', '2026-11-30T18:10:20-08:00'],
];

describe('relative times (mock mode)', () => {
  it.each(RELATIVE)('parses "%s"', async (text, title, dueAt) => {
    const { app } = makeApp();
    const res = await post(app, { text, now: NOW_EXACT, timezone: TZ });
    expect(res.status).toBe(200);
    expect(parseResultSchema.safeParse(res.body).success).toBe(true);
    expect(res.body).toMatchObject({ title, dueAt, missing: [] });
  });
});

describe('POST /parse (mock mode)', () => {
  it.each(PHRASES)('parses "%s"', async (text, expected) => {
    const { app } = makeApp();
    const res = await post(app, { text, now: NOW, timezone: TZ });
    expect(res.status).toBe(200);
    expect(parseResultSchema.safeParse(res.body).success).toBe(true);
    expect(res.body.severity).toBe(expected.severity);
    expect(res.body.dueAt).toBe(expected.dueAt);
    expect(res.body.missing).toEqual([]);
    expect(res.body.title).not.toMatch(/recu[eé]rdame/i);
  });

  it('reports a missing time and sets dueAt to null', async () => {
    const { app } = makeApp();
    const res = await post(app, { text: 'Recuérdame llamar a mi mamá mañana', now: NOW, timezone: TZ });
    expect(res.status).toBe(200);
    expect(res.body.missing).toEqual(['time']);
    expect(res.body.dueAt).toBeNull();
  });

  it('reports a missing date', async () => {
    const { app } = makeApp();
    const res = await post(app, { text: 'Recuérdame llamar a mi mamá a las 5', now: NOW, timezone: TZ });
    expect(res.body.missing).toEqual(['date']);
    expect(res.body.dueAt).toBeNull();
  });

  it('reports both missing', async () => {
    const { app } = makeApp();
    const res = await post(app, { text: 'Recuérdame regar las plantas', now: NOW, timezone: TZ });
    expect(res.body.missing).toEqual(['date', 'time']);
  });

  it('uses the daylight-saving offset when applicable', async () => {
    const { app } = makeApp();
    const res = await post(app, {
      text: 'Recuérdame llamar mañana a las 10',
      now: '2026-07-01T12:00:00-07:00',
      timezone: TZ,
    });
    expect(res.body.dueAt).toBe('2026-07-02T10:00:00-07:00');
  });

  it('rejects empty text with 400 EMPTY_TEXT', async () => {
    const { app } = makeApp();
    const res = await post(app, { text: '   ' });
    expect(res.status).toBe(400);
    expect(res.body.error).toBe('EMPTY_TEXT');
  });

  it('rejects an invalid timezone', async () => {
    const { app } = makeApp();
    const res = await post(app, { text: 'hola', timezone: 'Mars/Olympus' });
    expect(res.status).toBe(400);
  });
});

describe('route error mapping', () => {
  it('maps AI_INVALID to 502', async () => {
    const parser = vi.fn().mockRejectedValue(new AiInvalidError('bad'));
    const { app } = makeApp({}, { parser });
    const res = await post(app, { text: 'algo' });
    expect(res.status).toBe(502);
    expect(res.body).toEqual({ error: 'AI_INVALID' });
  });

  it('maps timeouts to 504', async () => {
    const parser = vi.fn().mockRejectedValue(new AiTimeoutError());
    const { app } = makeApp({}, { parser });
    const res = await post(app, { text: 'algo' });
    expect(res.status).toBe(504);
  });
});

describe('Gemini parser (real mode, fake client)', () => {
  const config = loadConfig({ APP_API_KEY: 'k', GEMINI_MODE: 'real', GEMINI_API_KEY: 'fake' });
  const input = { text: 'Recuérdame pagar la renta mañana a las 9', now: NOW, timezone: TZ };
  const good = {
    title: 'Pagar la renta',
    dueAt: '2026-12-01T09:00:00-08:00',
    severity: 'CRITICA',
    explanation: 'Es dinero con fecha límite.',
    missing: [],
  };
  const clientReturning = (...texts) => {
    const generateContent = vi.fn();
    texts.forEach((t) => generateContent.mockResolvedValueOnce({ text: t }));
    return { client: { models: { generateContent } }, generateContent };
  };

  it('sends the schema, JSON mime type and temperature 0.2', async () => {
    const { client, generateContent } = clientReturning(JSON.stringify(good));
    const result = await createParser(config, { client })(input);
    expect(result).toEqual(good);
    const arg = generateContent.mock.calls[0][0];
    expect(arg.model).toBe(config.GEMINI_MODEL);
    expect(arg.config.responseMimeType).toBe('application/json');
    expect(arg.config.temperature).toBe(0.2);
    expect(arg.config.responseSchema).toBeTruthy();
    expect(arg.contents).toContain(NOW);
  });

  it('retries once when the first answer is invalid', async () => {
    const { client, generateContent } = clientReturning('not json', JSON.stringify(good));
    const result = await createParser(config, { client })(input);
    expect(result).toEqual(good);
    expect(generateContent).toHaveBeenCalledTimes(2);
  });

  it('throws AI_INVALID after two invalid answers', async () => {
    const bad = JSON.stringify({ ...good, severity: 'MUY_ALTA' });
    const { client, generateContent } = clientReturning(bad, bad);
    await expect(createParser(config, { client })(input)).rejects.toMatchObject({ code: 'AI_INVALID' });
    expect(generateContent).toHaveBeenCalledTimes(2);
  });

  it('rejects dueAt together with missing fields', async () => {
    const inconsistent = JSON.stringify({ ...good, missing: ['time'] });
    const { client } = clientReturning(inconsistent, inconsistent);
    await expect(createParser(config, { client })(input)).rejects.toMatchObject({ code: 'AI_INVALID' });
  });

  it('retries when Gemini is overloaded (503)', async () => {
    const generateContent = vi
      .fn()
      .mockRejectedValueOnce(Object.assign(new Error('overloaded'), { status: 503 }))
      .mockResolvedValueOnce({ text: JSON.stringify(good) });
    const result = await createParser(config, { client: { models: { generateContent } }, retryDelayMs: 1 })(input);
    expect(result).toEqual(good);
    expect(generateContent).toHaveBeenCalledTimes(2);
  });

  it('throws AI_TIMEOUT when Gemini does not answer in time', async () => {
    const client = {
      models: {
        generateContent: ({ config: c }) =>
          new Promise((_, reject) => c.abortSignal.addEventListener('abort', () => reject(new Error('aborted')))),
      },
    };
    await expect(createParser(config, { client, timeoutMs: 20 })(input)).rejects.toMatchObject({
      code: 'AI_TIMEOUT',
    });
  });
});
