import { Router } from 'express';
import { requestSchema } from '../services/parseSchema.js';

/** POST /parse: text -> { title, dueAt, severity, explanation, missing } */
export function parseRouter({ config, parser }) {
  const router = Router();

  router.post('/parse', async (req, res) => {
    const body = requestSchema.safeParse(req.body ?? {});
    if (!body.success) {
      const empty = typeof req.body?.text !== 'string' || req.body.text.trim() === '';
      return res.status(400).json({ error: empty ? 'EMPTY_TEXT' : 'BAD_REQUEST' });
    }
    const { text, now, timezone } = body.data;
    try {
      const result = await parser({
        text,
        now: now ?? new Date().toISOString(),
        timezone: timezone ?? config.TZ,
      });
      return res.json(result);
    } catch (err) {
      if (err?.code === 'AI_TIMEOUT') return res.status(504).json({ error: 'AI_TIMEOUT' });
      if (err?.code === 'AI_INVALID') {
        console.error('[parse]', err.message);
        return res.status(502).json({ error: 'AI_INVALID' });
      }
      console.error('[parse] upstream error', err?.message ?? err);
      return res.status(502).json({ error: 'AI_UNAVAILABLE' });
    }
  });

  return router;
}
