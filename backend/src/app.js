import express from 'express';
import { auth } from './middleware/auth.js';
import { parseRouter } from './routes/parse.js';
import { whatsappRouter } from './routes/whatsapp.js';
import { webhookRouter } from './routes/webhook.js';
import { remindersRouter } from './routes/reminders.js';
import { createParser } from './services/gemini.js';
import { createWhatsappService } from './services/whatsapp.js';
import { evaluationRouter } from './routes/evaluation.js';
import { adminRouter } from './routes/admin.js';
import { startSenderJob } from './jobs/sender.js';

/**
 * Builds the Express app. Services are injected so tests can swap them.
 * @param {{config: object, db: import('better-sqlite3').Database, services?: object}} deps
 */
export function createApp({ config, db, services = {} }) {
  const app = express();
  app.disable('x-powered-by');

  const whatsappService = services.whatsapp ?? createWhatsappService(config);

  app.get('/health', (_req, res) => res.json({ ok: true }));

  app.use(
    express.json({
      limit: '100kb',
      verify: (req, _res, buf) => {
        req.rawBody = buf; // Meta signs the exact bytes, not re-serialized JSON
      },
    })
  );

  // Webhook does not use standard auth
  app.use('/webhook', webhookRouter({ config, db, whatsappService }));

  const evalStore = services.evalStore ?? null;
  // Evaluation dashboard: HTTP Basic auth with ADMIN_PASSWORD, not the app key
  app.use('/admin', adminRouter({ config, evalStore }));

  // From here on, everything requires X-App-Key and X-Device-Id
  app.use(auth(config, db));

  const parser = services.parser ?? createParser(config);
  app.use(parseRouter({ config, parser }));
  app.use('/whatsapp', whatsappRouter({ config, db, whatsappService }));
  app.use('/reminders', remindersRouter({ config, db }));
  app.use('/evaluation', evaluationRouter({ evalStore }));

  if (process.env.NODE_ENV !== 'test') {
    startSenderJob({ config, db, whatsappService });
  }

  // eslint-disable-next-line no-unused-vars
  app.use((err, _req, res, _next) => {
    if (err?.type === 'entity.parse.failed') return res.status(400).json({ error: 'BAD_JSON' });
    console.error(err);
    res.status(500).json({ error: 'INTERNAL' });
  });
  return app;
}
