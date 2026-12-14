// Telegram Bot API client. Replaces the WhatsApp Cloud API service.
// Same shape the rest of the backend already used: sendReminder / sendText, plus what linking needs.
// A bot can only write to someone who pressed "Start", so the person is identified by chat_id, not by phone.

// "09:06 p.m." already ends with a dot: don't add a second one.
const REMINDER_TEXT = (title, time) =>
  `🔔 Recordatorio: ${title} a las ${time}${/[.!?]$/.test(time) ? '' : '.'}\nResponde «listo» cuando lo hayas hecho.`;

export function createTelegramService(config) {
  if (config.TELEGRAM_MODE === 'mock') {
    return {
      mode: 'mock',
      getBotUsername: async () => 'AvisameMockBot',
      sendReminder: async (chatId, title, time) => {
        console.log(`[Telegram Mock] Sending reminder to ${chatId}: ${REMINDER_TEXT(title, time)}`);
        return { message_id: `mock_reminder_${Date.now()}` };
      },
      sendText: async (chatId, text) => {
        console.log(`[Telegram Mock] Sending text to ${chatId}: ${text}`);
        return { message_id: `mock_text_${Date.now()}` };
      },
      getUpdates: async () => [],
      deleteWebhook: async () => true,
    };
  }

  const base = `https://api.telegram.org/bot${config.TELEGRAM_BOT_TOKEN}`;

  /** Calls one Bot API method. `timeoutSec` is also the long-polling wait for getUpdates. */
  const call = async (method, payload = {}, { timeoutSec = 0 } = {}) => {
    const res = await fetch(`${base}/${method}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
      signal: AbortSignal.timeout((timeoutSec + 15) * 1000),
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok || !data.ok) {
      // Keep Telegram's code: 401 = bad token, 403 = user blocked the bot, 429 = too many messages.
      const err = new Error(`${data.description || 'Unknown Telegram API error'}${data.error_code ? ` (code ${data.error_code})` : ''}`);
      err.code = data.error_code;
      throw err;
    }
    return data.result;
  };

  let username = null;
  const sendText = async (chatId, text) => {
    const m = await call('sendMessage', { chat_id: chatId, text, disable_web_page_preview: true });
    return { message_id: String(m.message_id) };
  };

  return {
    mode: 'real',
    /** Bot username (without @), cached. Needed to build the t.me/<bot>?start=<code> link. */
    getBotUsername: async () => {
      if (!username) username = (await call('getMe')).username;
      return username;
    },
    sendReminder: (chatId, title, time) => sendText(chatId, REMINDER_TEXT(title, time)),
    sendText,
    getUpdates: ({ offset, timeout = 25 }) =>
      call('getUpdates', { offset, timeout, allowed_updates: ['message'] }, { timeoutSec: timeout }),
    // getUpdates refuses to work while a webhook is set.
    deleteWebhook: () => call('deleteWebhook'),
    getMe: () => call('getMe'),
    getWebhookInfo: () => call('getWebhookInfo'),
  };
}
