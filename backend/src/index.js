import { loadConfig } from './config.js';
import { openDb } from './db.js';
import { createApp } from './app.js';

const config = loadConfig();
process.env.TZ = config.TZ;
const db = openDb(config.DB_PATH);
const app = createApp({ config, db });

app.listen(config.PORT, () => {
  console.log(`Avisame backend on :${config.PORT} (gemini=${config.GEMINI_MODE}, whatsapp=${config.WHATSAPP_MODE})`);
});
