import { Router } from 'express';

export function remindersRouter({ config, db }) {
  const router = Router();

  const updateSends = db.transaction((id, deviceId, title, dueAt, sends) => {
    db.prepare('INSERT OR REPLACE INTO reminders (id, device_id, title, due_at, status) VALUES (?, ?, ?, ?, "PENDIENTE")').run(id, deviceId, title, dueAt);
    db.prepare('DELETE FROM sends WHERE reminder_id = ?').run(id);
    const stmt = db.prepare('INSERT INTO sends (reminder_id, send_at, state, attempts) VALUES (?, ?, "PENDIENTE", 0)');
    for (const sendAt of sends) {
      stmt.run(id, sendAt);
    }
  });

  router.post('/', (req, res) => {
    const { id, title, dueAt, sends } = req.body;
    updateSends(id, req.deviceId, title, dueAt, sends);
    res.json({ ok: true });
  });

  router.put('/:id', (req, res) => {
    const { title, dueAt, sends } = req.body;
    updateSends(req.params.id, req.deviceId, title, dueAt, sends);
    res.json({ ok: true });
  });

  router.delete('/:id', (req, res) => {
    db.prepare('DELETE FROM sends WHERE reminder_id = ?').run(req.params.id);
    db.prepare('DELETE FROM reminders WHERE id = ?').run(req.params.id);
    res.json({ ok: true });
  });

  router.get('/status', (req, res) => {
    const ids = req.query.ids ? req.query.ids.split(',') : [];
    if (ids.length === 0) return res.json({});

    const placeholders = ids.map(() => '?').join(',');
    const rows = db.prepare(`SELECT id, status FROM reminders WHERE device_id = ? AND id IN (${placeholders})`).all(req.deviceId, ...ids);

    const result = {};
    for (const row of rows) result[row.id] = row.status;
    res.json(result);
  });

  return router;
}
