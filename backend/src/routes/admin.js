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

/** Evaluation dashboard. Protected with HTTP Basic auth (any user, password = ADMIN_PASSWORD). */
export function adminRouter({ config, evalStore }) {
  const router = Router();

  router.use((req, res, next) => {
    if (!config.ADMIN_PASSWORD || !evalStore) return res.status(404).end();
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
