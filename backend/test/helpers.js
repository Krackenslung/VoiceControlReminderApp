import { loadConfig } from '../src/config.js';
import { openDb } from '../src/db.js';
import { createApp } from '../src/app.js';

export const APP_KEY = 'test-key';
export const DEVICE = '11111111-2222-3333-4444-555555555555';
export const headers = { 'X-App-Key': APP_KEY, 'X-Device-Id': DEVICE };

export function makeApp(overrides = {}, services = {}) {
  const config = loadConfig({
    APP_API_KEY: APP_KEY,
    GEMINI_MODE: 'mock',
    WHATSAPP_MODE: 'mock',
    WHATSAPP_VERIFY_TOKEN: 'verify-me',
    WHATSAPP_APP_SECRET: 'app-secret',
    ...overrides,
  });
  const db = openDb(':memory:');
  const app = createApp({ config, db, services });
  return { app, db, config };
}
