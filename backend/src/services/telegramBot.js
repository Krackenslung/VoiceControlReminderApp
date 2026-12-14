// What the bot does with messages people send it. Replaces routes/webhook.js.
// Updates are fetched with long polling (getUpdates), so no public URL or webhook is needed.

const DONE_WORDS = new Set(['listo', 'hecho', 'ya']);
const STOP_WORDS = new Set(['baja', '/stop', '/baja']);

/** Returns `async handleUpdate(update)`; exported separately so tests can feed it updates directly. */
export function createUpdateHandler({ db, telegramService }) {
  const findLink = db.prepare('SELECT device_id, expires_at FROM telegram_links WHERE code = ?');
  const dropLink = db.prepare('DELETE FROM telegram_links WHERE code = ?');
  const findDevice = db.prepare('SELECT device_id, opted_out FROM devices WHERE chat_id = ? AND verified = 1');

  const link = db.transaction((deviceId, chatId, username) => {
    // One chat belongs to one device: if it was linked to an older install, release it.
    db.prepare('UPDATE devices SET chat_id = NULL, tg_username = NULL, verified = 0 WHERE chat_id = ? AND device_id <> ?').run(chatId, deviceId);
    db.prepare(
      `INSERT INTO devices (device_id, chat_id, tg_username, verified, opted_out, created_at) VALUES (?, ?, ?, 1, 0, ?)
       ON CONFLICT(device_id) DO UPDATE SET chat_id = excluded.chat_id, tg_username = excluded.tg_username, verified = 1, opted_out = 0`
    ).run(deviceId, chatId, username, Date.now());
  });

  return async function handleUpdate(update) {
    const message = update?.message;
    if (!message || typeof message.text !== 'string' || message.chat?.type !== 'private') return;
    const chatId = String(message.chat.id);
    const raw = message.text.trim();
    const text = raw.toLowerCase();
    const reply = (t) => telegramService.sendText(chatId, t);

    // "/start <code>" is what Telegram sends when the person taps the link opened from the app.
    const start = /^\/start(?:@\w+)?(?:\s+(\S+))?$/i.exec(raw);
    if (start) {
      const code = start[1];
      const row = code ? findLink.get(code) : undefined;
      if (!code) {
        return reply('Hola, soy el bot de Avisame. Para conectarme abre la app → Perfil → Telegram y toca «Abrir Telegram».');
      }
      if (!row || row.expires_at < Date.now()) {
        return reply('Ese enlace ya venció. Genera uno nuevo desde la app (Perfil → Telegram).');
      }
      link(row.device_id, chatId, message.from?.username ? `@${message.from.username}` : null);
      dropLink.run(code);
      return reply(
        '¡Listo! Avisame quedó conectado.\n' +
          'Te escribiré aquí cuando un recordatorio sea Alto o Crítico.\n' +
          'Responde «listo» para marcar uno como hecho, o «baja» para dejar de recibir mensajes.'
      );
    }

    const device = findDevice.get(chatId);
    if (!device) return; // unknown chat: stay quiet instead of answering strangers

    if (STOP_WORDS.has(text)) {
      db.prepare('UPDATE devices SET opted_out = 1 WHERE device_id = ?').run(device.device_id);
      return reply('Listo. Ya no te enviaré mensajes. Puedes volver a conectarte desde la app.');
    }

    if (!device.opted_out && DONE_WORDS.has(text)) {
      // the reminder whose send is closest to now
      const next = db
        .prepare(
          `SELECT r.id FROM reminders r JOIN sends s ON r.id = s.reminder_id
           WHERE r.device_id = ? AND r.status = 'PENDIENTE'
           ORDER BY ABS(s.send_at - ?) ASC LIMIT 1`
        )
        .get(device.device_id, Date.now());
      if (next) {
        db.prepare("UPDATE reminders SET status = 'COMPLETADO', completed_at = ? WHERE id = ?").run(Date.now(), next.id);
        db.prepare('DELETE FROM sends WHERE reminder_id = ?').run(next.id);
        return reply('¡Listo! Lo marqué como hecho.');
      }
    }
  };
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

/** Long-polling loop. Returns a function that stops it. */
export function startTelegramPolling({ telegramService, handleUpdate, log = console }) {
  let stopped = false;
  let offset = 0;
  (async () => {
    try {
      await telegramService.deleteWebhook();
    } catch (e) {
      log.error('[telegram] could not clear webhook:', e.message);
    }
    while (!stopped) {
      try {
        const updates = await telegramService.getUpdates({ offset, timeout: 25 });
        for (const u of updates) {
          offset = u.update_id + 1; // advance first: a bad message must not be fetched forever
          try {
            await handleUpdate(u);
          } catch (e) {
            log.error('[telegram] error handling update', e.message);
          }
        }
      } catch (e) {
        log.error('[telegram] polling error:', e.message);
        await sleep(5000);
      }
    }
  })();
  return () => {
    stopped = true;
  };
}
