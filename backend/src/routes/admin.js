import crypto from 'node:crypto';
import { Router } from 'express';
import fs from 'node:fs';
import { buildSummary, buildReminders, remindersCsv, eventsCsv } from '../services/report.js';

const page = fs.readFileSync(new URL('../admin/index.html', import.meta.url), 'utf8');

function safeEqual(a, b) {
  const ab = crypto.createHash('sha256').update(String(a ?? '')).digest();
  const bb = crypto.createHash('sha256').update(String(b ?? '')).digest();
  return crypto.timingSafeEqual(ab, bb);
}

const LOOPBACK = new Set(['127.0.0.1', '::1', '::ffff:127.0.0.1']);
const LOCAL_HOSTS = new Set(['localhost', '127.0.0.1', '[::1]']);
// Added by reverse proxies and tunnels (Cloudflare always sets the first two; a remote visitor cannot remove them).
const PROXY_HEADERS = ['x-forwarded-for', 'x-forwarded-host', 'x-real-ip', 'forwarded', 'cf-connecting-ip', 'cf-ray', 'cf-visitor'];

/**
 * True only for someone using this very computer. A tunnel (cloudflared) also connects from 127.0.0.1,
 * so the socket address is not enough: proxy headers must be absent, and the Host must be localhost
 * (which also stops DNS-rebinding from a web page open in the local browser).
 */
export function isLocalRequest(req) {
  if (!LOOPBACK.has(req.socket?.remoteAddress)) return false;
  if (PROXY_HEADERS.some((h) => req.headers[h] !== undefined)) return false;
  const host = String(req.headers.host ?? '').toLowerCase().replace(/:\d+$/, '');
  return LOCAL_HOSTS.has(host);
}

/**
 * Evaluation dashboard. From this computer it needs no password (ADMIN_LOCAL_NO_AUTH=false turns that off);
 * from anywhere else, including the public tunnel, it needs HTTP Basic auth (any user, password = ADMIN_PASSWORD).
 */
export function adminRouter({ config, evalStore }) {
  const router = Router();

  router.use((req, res, next) => {
    if (!evalStore) return res.status(404).end();
    if (config.ADMIN_LOCAL_NO_AUTH && isLocalRequest(req)) return next();
    if (!config.ADMIN_PASSWORD) return res.status(404).end();
    const header = req.get('Authorization') ?? '';
    const decoded = header.startsWith('Basic ') ? Buffer.from(header.slice(6), 'base64').toString() : '';
    const password = decoded.slice(decoded.indexOf(':') + 1);
    if (!decoded.includes(':') || !safeEqual(password, config.ADMIN_PASSWORD)) {
      res.set('WWW-Authenticate', 'Basic realm="Avisame evaluacion"');
      return res.status(401).end();
    }
    next();
  });

  router.get('/', (_req, res) => res.type('html').send(page));

  router.get('/api/summary', async (_req, res, next) => {
    try {
      const events = await evalStore.listEvents();
      res.json({ summary: buildSummary(events), reminders: buildReminders(events).reverse().slice(0, 200) });
    } catch (err) {
      next(err);
    }
  });

  router.get('/export/recordatorios.csv', async (_req, res, next) => {
    try {
      res.attachment('avisame_recordatorios.csv').type('text/csv').send(remindersCsv(await evalStore.listEvents()));
    } catch (err) {
      next(err);
    }
  });

  router.get('/export/eventos.csv', async (_req, res, next) => {
    try {
      res.attachment('avisame_eventos.csv').type('text/csv').send(eventsCsv(await evalStore.listEvents()));
    } catch (err) {
      next(err);
    }
  });

  return router;
}
