import { Router } from 'express';
import crypto from 'crypto';

export function whatsappRouter({ config, db, whatsappService }) {
  const router = Router();

  // POST /whatsapp/verify/start -> { phone }
  router.post('/verify/start', async (req, res) => {
    const { phone } = req.body;
    if (!phone) return res.status(400).json({ error: 'MISSING_PHONE' });

    // In mock mode, the code is always 123456
    const code = config.WHATSAPP_MODE === 'mock' ? '123456' : Math.floor(100000 + Math.random() * 900000).toString();
    const codeHash = crypto.createHash('sha256').update(code).digest('hex');
    const expiresAt = Date.now() + 10 * 60 * 1000;

    const stmt = db.prepare('INSERT OR REPLACE INTO verifications (phone, device_id, code_hash, expires_at, attempts) VALUES (?, ?, ?, ?, ?)');
    stmt.run(phone, req.deviceId, codeHash, expiresAt, 0);

    try {
      await whatsappService.sendVerification(phone, code);
      res.json({ ok: true });
    } catch (err) {
      res.status(502).json({ error: 'WHATSAPP_API_ERROR' });
    }
  });

  // POST /whatsapp/verify/check -> { phone, code }
  router.post('/verify/check', (req, res) => {
    const { phone, code } = req.body;
    if (!phone || !code) return res.status(400).json({ error: 'MISSING_DATA' });

    const codeHash = crypto.createHash('sha256').update(code).digest('hex');
    const row = db.prepare('SELECT * FROM verifications WHERE phone = ? AND device_id = ?').get(phone, req.deviceId);

    if (!row || row.expires_at < Date.now()) return res.status(400).json({ error: 'CODE_EXPIRED' });
    if (row.attempts >= 5) return res.status(400).json({ error: 'TOO_MANY_ATTEMPTS' });

    if (row.code_hash !== codeHash) {
      db.prepare('UPDATE verifications SET attempts = attempts + 1 WHERE phone = ?').run(phone);
      return res.status(400).json({ error: 'INVALID_CODE' });
    }

    db.prepare('DELETE FROM verifications WHERE phone = ?').run(phone);

    const insertDevice = db.prepare('INSERT OR REPLACE INTO devices (device_id, phone, verified, opted_out, created_at) VALUES (?, ?, 1, 0, ?)');
    insertDevice.run(req.deviceId, phone, Date.now());

    res.json({ ok: true });
  });

  // DELETE /whatsapp
  router.delete('/', (req, res) => {
    db.prepare('DELETE FROM devices WHERE device_id = ?').run(req.deviceId);
    db.prepare('DELETE FROM reminders WHERE device_id = ?').run(req.deviceId);
    res.json({ ok: true });
  });

  return router;
}
