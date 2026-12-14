import { Router } from 'express';
import crypto from 'crypto';

const LINK_TTL_MS = 10 * 60 * 1000;

/** Linking a device to a Telegram chat: the app asks for a link, the person taps it, the bot confirms. */
export function telegramRouter({ config, db, telegramService }) {
  const router = Router();

  // POST /telegram/link/start -> { code, botUsername, url, expiresAt }
  router.post('/link/start', async (req, res) => {
    let botUsername;
    try {
      botUsername = await telegramService.getBotUsername();
    } catch (err) {
      console.error('[telegram] getMe failed', err.message);
      return res.status(502).json({ error: 'TELEGRAM_API_ERROR' });
    }
    const code = crypto.randomBytes(9).toString('base64url'); // 12 chars, valid for ?start=
    const expiresAt = Date.now() + LINK_TTL_MS;
    db.transaction(() => {
      db.prepare('DELETE FROM telegram_links WHERE device_id = ? OR expires_at < ?').run(req.deviceId, Date.now());
      db.prepare('INSERT INTO telegram_links (code, device_id, expires_at) VALUES (?, ?, ?)').run(code, req.deviceId, expiresAt);
    })();
    res.json({ ok: true, code, botUsername, url: `https://t.me/${botUsername}?start=${code}`, expiresAt });
  });

  // GET /telegram/link/status -> { linked, username? }. The app polls this while the person is in Telegram.
  router.get('/link/status', (req, res) => {
    if (config.TELEGRAM_MODE === 'mock') {
      // No bot in mock mode: a pending link counts as confirmed, so the whole flow can be tried offline.
      const pending = db.prepare('SELECT code FROM telegram_links WHERE device_id = ? AND expires_at >= ?').get(req.deviceId, Date.now());
      if (pending) {
        db.prepare('UPDATE devices SET chat_id = ?, tg_username = ?, verified = 1, opted_out = 0 WHERE device_id = ?').run(
          `mock-${req.deviceId}`, '@mock_user', req.deviceId
        );
        db.prepare('DELETE FROM telegram_links WHERE device_id = ?').run(req.deviceId);
      }
    }
    const d = db.prepare('SELECT tg_username FROM devices WHERE device_id = ? AND verified = 1 AND chat_id IS NOT NULL').get(req.deviceId);
    res.json(d ? { linked: true, username: d.tg_username ?? null } : { linked: false });
  });

  // DELETE /telegram -> forget this device's chat and its pending reminders
  router.delete('/', (req, res) => {
    db.prepare('DELETE FROM telegram_links WHERE device_id = ?').run(req.deviceId);
    db.prepare('DELETE FROM devices WHERE device_id = ?').run(req.deviceId);
    db.prepare('DELETE FROM reminders WHERE device_id = ?').run(req.deviceId);
    res.json({ ok: true });
  });

  return router;
}
