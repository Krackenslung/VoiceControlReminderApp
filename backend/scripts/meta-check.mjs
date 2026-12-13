// Usage: npm run meta:check   (reads backend/.env). Sends no WhatsApp messages.
import { loadConfig } from '../src/config.js';
import { checkMeta } from '../src/services/metaCheck.js';

const icon = { ok: 'OK  ', warn: 'AVISO', fail: 'FALLA' };
let config;
try {
  config = loadConfig();
} catch (err) {
  console.error(err.message);
  process.exit(2);
}
const results = await checkMeta(config);
for (const r of results) console.log(`[${icon[r.status]}] ${r.label}${r.detail ? ` - ${r.detail}` : ''}`);
const failed = results.filter((r) => r.status === 'fail').length;
const warned = results.filter((r) => r.status === 'warn').length;
console.log(failed ? `\n${failed} problema(s) por resolver.` : warned ? '\nSin fallas, pero revisa los avisos.' : '\nTodo listo para WhatsApp real.');
process.exit(failed ? 1 : 0);
