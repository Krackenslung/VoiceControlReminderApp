import express from 'express';
import { auth } from './middleware/auth.js';
import { parseRouter } from './routes/parse.js';
import { createParser } from './services/gemini.js';

/**
 * Builds the Express app. Services are injected so tests can swap them.
 * @param {{config: object, db: import('better-sqlite3').Database, services?: object}} deps
 */
export function createApp({ config, db, services = {} }) {
  const app = express();
  app.disable('x-powered-by');

  app.get('/health', (_req, res) => res.json({ ok: true }));

  app.use(express.json({ limit: '100kb' }));
  app.use(auth(config, db));

  const parser = services.parser ?? createParser(config);
  app.use(parseRouter({ config, parser }));

  // eslint-disable-next-line no-unused-vars
  app.use((err, _req, res, _next) => {
    if (err?.type === 'entity.parse.failed') return res.status(400).json({ error: 'BAD_JSON' });
    console.error(err);
    res.status(500).json({ error: 'INTERNAL' });
  });
  return app;
}
