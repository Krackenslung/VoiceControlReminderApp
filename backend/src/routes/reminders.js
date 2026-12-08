import { Router } from 'express';
import { z } from 'zod';

const bodySchema = z.object({
  title: z.string().trim().min(1).max(200),
  dueAt: z.number().int().positive(), // epoch millis
  sends: z.array(z.number().int().positive()).max(10),
});

export function remindersRouter({ db }) {
  const router = Router();

  const owner = db.prepare('SELECT device_id FROM reminders WHERE id = ?');

  const replaceSends = db.transaction((id, deviceId, title, dueAt, sends) => {
    db.prepare(
      `INSERT INTO reminders (id, device_id, title, due_at, status) VALUES (?, ?, ?, ?, 'PENDIENTE')
       ON CONFLICT(id) DO UPDATE SET title = excluded.title, due_at = excluded.due_at, status = 'PENDIENTE'`
    ).run(id, deviceId, title, dueAt);
    db.prepare('DELETE FROM sends WHERE reminder_id = ?').run(id);
    const stmt = db.prepare(
      `INSERT INTO sends (reminder_id, send_at, state, attempts) VALUES (?, ?, 'PENDIENTE', 0)`
    );
    for (const sendAt of sends) stmt.run(id, sendAt);
  });

  // Handles both POST and PUT. Rejects ids that belong to another device.
  const save = (id, req, res) => {
    const body = bodySchema.safeParse(req.body ?? {});
    if (!id || !body.success) return res.status(400).json({ error: 'BAD_REQUEST' });
    const existing = owner.get(id);
    if (existing && existing.device_id !== req.deviceId) return res.status(403).json({ error: 'FORBIDDEN' });
    const { title, dueAt, sends } = body.data;
    replaceSends(id, req.deviceId, title, dueAt, sends);
    return res.json({ ok: true });
  };

  router.post('/', (req, res) => save(req.body?.id, req, res));
  router.put('/:id', (req, res) => save(req.params.id, req, res));

  router.delete('/:id', (req, res) => {
    const existing = owner.get(req.params.id);
    if (existing && existing.device_id !== req.deviceId) return res.status(403).json({ error: 'FORBIDDEN' });
    db.prepare('DELETE FROM sends WHERE reminder_id = ?').run(req.params.id);
    db.prepare('DELETE FROM reminders WHERE id = ?').run(req.params.id);
    res.json({ ok: true });
  });

  router.get('/status', (req, res) => {
    const ids = String(req.query.ids ?? '')
      .split(',')
      .filter(Boolean)
      .slice(0, 200);
    if (ids.length === 0) return res.json({});
    const placeholders = ids.map(() => '?').join(',');
    const rows = db
      .prepare(`SELECT id, status FROM reminders WHERE device_id = ? AND id IN (${placeholders})`)
      .all(req.deviceId, ...ids);
    res.json(Object.fromEntries(rows.map((r) => [r.id, r.status])));
  });

  return router;
}
