// Usage: npm run telegram:check   (reads backend/.env). Sends no Telegram messages.
import { loadConfig } from '../src/config.js';
import { checkTelegram } from '../src/services/telegramCheck.js';

const icon = { ok: 'OK  ', warn: 'AVISO', fail: 'FALLA' };
let config;
try {
  config = loadConfig();
} catch (err) {
  console.error(err.message);
  process.exit(2);
}
const results = await checkTelegram(config);
for (const r of results) console.log(`[${icon[r.status]}] ${r.label}${r.detail ? ` - ${r.detail}` : ''}`);
const failed = results.filter((r) => r.status === 'fail').length;
const warned = results.filter((r) => r.status === 'warn').length;
console.log(failed ? `\n${failed} problema(s) por resolver.` : warned ? '\nTodo bien; revisa los avisos.' : '\nTodo en orden.');
process.exit(failed ? 1 : 0);
