// Checks the Telegram setup without sending any message. Used by `npm run telegram:check`.
// Returns [{ label, status: 'ok' | 'warn' | 'fail', detail }].
import { createTelegramService } from './telegram.js';

export async function checkTelegram(config, service = null) {
  const out = [];
  const add = (label, status, detail = '') => out.push({ label, status, detail });

  if (config.TELEGRAM_MODE === 'mock') {
    add('TELEGRAM_MODE', 'warn', 'Esta en "mock": no se manda nada a Telegram. Cambialo a "real" cuando todo lo de abajo este en OK.');
  } else {
    add('TELEGRAM_MODE', 'ok', 'real');
  }

  if (!config.TELEGRAM_BOT_TOKEN) {
    add('TELEGRAM_BOT_TOKEN', 'fail', 'vacia. Crea el bot con @BotFather (/newbot) y pega el token en backend/.env');
    add('Conexion con Telegram', 'warn', 'No se probo: falta el token.');
    return out;
  }
  if (!/^\d+:[\w-]{20,}$/.test(config.TELEGRAM_BOT_TOKEN)) {
    add('TELEGRAM_BOT_TOKEN', 'fail', 'no parece un token de BotFather (debe verse como 123456789:AA...)');
    return out;
  }
  add('TELEGRAM_BOT_TOKEN', 'ok', 'tiene el formato correcto');

  // The real client is needed here even if the app runs in mock mode, to test the token.
  const tg = service ?? createTelegramService({ ...config, TELEGRAM_MODE: 'real' });
  try {
    const me = await tg.getMe();
    add('Conexion con Telegram', 'ok', `bot @${me.username} (${me.first_name})`);
    add('Enlace de conexion', 'ok', `https://t.me/${me.username}?start=<codigo>`);
  } catch (e) {
    add('Conexion con Telegram', 'fail', e.code === 401 ? 'Telegram rechazo el token (401). Copialo otra vez desde @BotFather.' : e.message);
    return out;
  }

  try {
    const info = await tg.getWebhookInfo();
    if (info.url) add('Webhook', 'warn', `hay un webhook puesto (${info.url}); el servidor lo quita solo al arrancar porque lee mensajes por polling.`);
    else add('Webhook', 'ok', 'ninguno (correcto: se usa polling)');
  } catch (e) {
    add('Webhook', 'warn', e.message);
  }
  return out;
}
