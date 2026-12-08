import cron from 'node-cron';

export function startSenderJob({ config, db, whatsappService }) {
  // Run every minute
  cron.schedule('* * * * *', async () => {
    const now = Date.now();

    // Find pending sends up to now
    const pending = db.prepare(`
      SELECT s.id as send_id, s.reminder_id, r.title, r.due_at, d.phone, d.opted_out
      FROM sends s
      JOIN reminders r ON s.reminder_id = r.id
      JOIN devices d ON r.device_id = d.device_id
      WHERE s.state = 'PENDIENTE' AND s.send_at <= ? AND d.verified = 1 AND r.status = 'PENDIENTE'
    `).all(now);

    for (const send of pending) {
      if (send.opted_out) {
        db.prepare('UPDATE sends SET state = "CANCELADO" WHERE id = ?').run(send.send_id);
        continue;
      }

      // Format time: "09:00"
      const date = new Date(send.due_at);
      const timeStr = date.toLocaleTimeString('es-MX', {
        hour: '2-digit', minute: '2-digit', timeZone: config.TZ
      });

      try {
        const result = await whatsappService.sendReminder(send.phone, send.title, timeStr);
        db.prepare('UPDATE sends SET state = "ENVIADO", sent_at = ?, wa_message_id = ? WHERE id = ?')
          .run(Date.now(), result.message_id, send.send_id);
      } catch (err) {
        console.error(`[sender] failed to send reminder ${send.reminder_id}`, err);
        db.prepare('UPDATE sends SET state = "ERROR", attempts = attempts + 1, error = ? WHERE id = ?')
          .run(err.message || 'Error', send.send_id);
      }
    }
  });
}
