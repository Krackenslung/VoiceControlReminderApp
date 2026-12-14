import cron from 'node-cron';

const MAX_ATTEMPTS = 2; // first try + one retry

/** Sends every due, pending Telegram reminder. Exported so tests can call it directly. */
export async function runSender({ config, db, telegramService, now = Date.now() }) {
  const pending = db
    .prepare(
      `SELECT s.id AS send_id, s.reminder_id, s.attempts, r.title, r.due_at, d.chat_id, d.opted_out
       FROM sends s
       JOIN reminders r ON s.reminder_id = r.id
       JOIN devices d ON r.device_id = d.device_id
       WHERE (s.state = 'PENDIENTE' OR (s.state = 'ERROR' AND s.attempts < ?))
         AND s.send_at <= ? AND d.verified = 1 AND d.chat_id IS NOT NULL AND r.status = 'PENDIENTE'`
    )
    .all(MAX_ATTEMPTS, now);

  for (const send of pending) {
    if (send.opted_out) {
      db.prepare(`UPDATE sends SET state = 'CANCELADO' WHERE id = ?`).run(send.send_id);
      continue;
    }

    const timeStr = new Date(send.due_at).toLocaleTimeString('es-MX', {
      hour: '2-digit',
      minute: '2-digit',
      timeZone: config.TZ,
    });

    try {
      const result = await telegramService.sendReminder(send.chat_id, send.title, timeStr);
      db.prepare(`UPDATE sends SET state = 'ENVIADO', sent_at = ?, message_id = ? WHERE id = ?`).run(
        Date.now(),
        result.message_id,
        send.send_id
      );
    } catch (err) {
      console.error(`[sender] failed to send reminder ${send.reminder_id}`, err);
      db.prepare(`UPDATE sends SET state = 'ERROR', attempts = attempts + 1, error = ? WHERE id = ?`).run(
        err.message || 'Error',
        send.send_id
      );
    }
  }
}

export function startSenderJob(deps) {
  let running = false;
  cron.schedule('* * * * *', async () => {
    if (running) return; // don't overlap if Telegram is slow
    running = true;
    try {
      await runSender(deps);
    } finally {
      running = false;
    }
  });
}
