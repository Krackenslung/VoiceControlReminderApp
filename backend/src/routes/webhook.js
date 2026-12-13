import { Router } from 'express';
import crypto from 'crypto';
import { phoneVariants, SQL_PHONE_DIGITS } from '../phone.js';

export function webhookRouter({ config, db, whatsappService }) {
  const router = Router();

  router.get('/', (req, res) => {
    const mode = req.query['hub.mode'];
    const token = req.query['hub.verify_token'];
    const challenge = req.query['hub.challenge'];

    if (mode === 'subscribe' && token === config.WHATSAPP_VERIFY_TOKEN) {
      return res.status(200).send(challenge);
    }
    return res.sendStatus(403);
  });

  router.post('/', async (req, res) => {
    // Validate signature
    if (config.WHATSAPP_MODE === 'real') {
      const signature = req.headers['x-hub-signature-256'];
      if (!signature) return res.sendStatus(401);

      const expected = 'sha256=' + crypto.createHmac('sha256', config.WHATSAPP_APP_SECRET)
        .update(req.rawBody ?? Buffer.alloc(0))
        .digest('hex');

      const a = Buffer.from(String(signature));
      const b = Buffer.from(expected);
      if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) return res.sendStatus(401);
    }

    try {
      const entry = req.body.entry?.[0];
      const changes = entry?.changes?.[0];
      const value = changes?.value;
      const message = value?.messages?.[0];

      if (message && message.type === 'text') {
        const phone = message.from;
        const text = message.text.body.trim().toLowerCase();

        // Meta reports the sender as digits only, and for Mexico may use 521… while the app saved 52… (or the reverse).
        const variants = phoneVariants(phone);
        const device = variants.length
          ? db.prepare(`SELECT device_id, opted_out FROM devices WHERE ${SQL_PHONE_DIGITS} IN (${variants.map(() => '?').join(',')})`).get(...variants)
          : undefined;

        if (device) {
          if (text === 'baja') {
            db.prepare('UPDATE devices SET opted_out = 1 WHERE device_id = ?').run(device.device_id);
            await whatsappService.sendText(phone, "Listo. Ya no te enviaré mensajes. Puedes volver a conectarte desde la app.");
          }
          else if (!device.opted_out && (text === 'listo' || text === 'hecho' || text === 'ya')) {
            // find the next pending or recently sent reminder
            const nextSend = db.prepare(`
              SELECT r.id, r.title
              FROM reminders r
              JOIN sends s ON r.id = s.reminder_id
              WHERE r.device_id = ? AND r.status = 'PENDIENTE'
              ORDER BY ABS(s.send_at - ?) ASC
              LIMIT 1
            `).get(device.device_id, Date.now());

            if (nextSend) {
              db.prepare("UPDATE reminders SET status = 'COMPLETADO', completed_at = ? WHERE id = ?").run(Date.now(), nextSend.id);
              db.prepare('DELETE FROM sends WHERE reminder_id = ?').run(nextSend.id);
              await whatsappService.sendText(phone, "¡Listo! Lo marqué como hecho.");
            }
          }
        }
      }
    } catch (e) {
      console.error('[webhook] error processing message', e);
    }

    res.sendStatus(200);
  });

  return router;
}
