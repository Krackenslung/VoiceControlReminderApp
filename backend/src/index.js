import { loadConfig } from './config.js';
import { openDb } from './db.js';
import { createApp } from './app.js';
import { createPgEvalStore } from './services/evalStore.js';

const config = loadConfig();
process.env.TZ = config.TZ;
const db = openDb(config.DB_PATH);
let evalStore = null;
if (config.DATABASE_URL) {
  evalStore = createPgEvalStore(config.DATABASE_URL);
  await evalStore.init();
} else {
  console.warn('DATABASE_URL not set: evaluation upload and dashboard are disabled');
}
const app = createApp({ config, db, services: { evalStore } });

app.listen(config.PORT, () => {
  console.log(`Avisame backend on :${config.PORT} (gemini=${config.GEMINI_MODE}, whatsapp=${config.WHATSAPP_MODE})`);
});
