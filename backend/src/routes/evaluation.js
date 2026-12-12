import { Router } from 'express';
import { z } from 'zod';

const eventSchema = z.object({
  localId: z.number().int().nonnegative(),
  reminderId: z.string().max(64).nullable().optional(),
  type: z.string().min(1).max(64),
  at: z.number().int().positive(), // epoch millis
  payload: z.record(z.string(), z.unknown()),
});
const bodySchema = z.object({ events: z.array(eventSchema).min(1).max(500) });

/** POST /evaluation/events: the app uploads its evaluation events. Safe to repeat. */
export function evaluationRouter({ evalStore }) {
  const router = Router();
  router.post('/events', async (req, res, next) => {
    if (!evalStore) return res.status(503).json({ error: 'EVAL_DISABLED' });
    const body = bodySchema.safeParse(req.body ?? {});
    if (!body.success) return res.status(400).json({ error: 'BAD_REQUEST' });
    try {
      const accepted = await evalStore.insertEvents(req.deviceId, body.data.events);
      res.json({ received: body.data.events.length, accepted });
    } catch (err) {
      next(err);
    }
  });
  return router;
}
