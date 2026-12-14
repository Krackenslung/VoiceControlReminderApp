import 'dotenv/config';
import { z } from 'zod';

// Strip inline comments like "mock   # real | mock" copied from .env.example.
const clean = (v) => (typeof v === 'string' ? v.replace(/\s+#.*$/, '').trim() : v);

const schema = z
  .object({
    PORT: z.coerce.number().int().default(3000),
    APP_API_KEY: z.string().min(1, 'APP_API_KEY is required'),
    GEMINI_API_KEY: z.string().default(''),
    GEMINI_MODEL: z.string().default('gemini-3.6-flash'),
    GEMINI_TIMEOUT_MS: z.coerce.number().int().min(1000).max(120000).default(45000),
    GEMINI_MODE: z.enum(['real', 'mock']).default('mock'),
    // Telegram replaced WhatsApp (see DECISIONES.md). mock = no network, messages are only logged.
    TELEGRAM_MODE: z.enum(['real', 'mock']).default('mock'),
    // Token from @BotFather, e.g. 123456789:AA... (never in the APK, never in git)
    TELEGRAM_BOT_TOKEN: z.string().default(''),
    DATABASE_URL: z.string().optional(),
    ADMIN_PASSWORD: z.string().min(8, 'ADMIN_PASSWORD must have at least 8 characters').optional(),
    // Panel /admin without password when opened from this same computer (not through the tunnel)
    ADMIN_LOCAL_NO_AUTH: z.enum(['true', 'false']).default('true').transform((v) => v === 'true'),
    DB_PATH: z.string().default('./data/avisame.db'),
    TZ: z.string().default('America/Tijuana'),
  })
  .superRefine((c, ctx) => {
    if (c.GEMINI_MODE === 'real' && !c.GEMINI_API_KEY) {
      ctx.addIssue({ code: 'custom', path: ['GEMINI_API_KEY'], message: 'required when GEMINI_MODE=real' });
    }
    if (c.TELEGRAM_MODE === 'real') {
      if (!c.TELEGRAM_BOT_TOKEN) {
        ctx.addIssue({ code: 'custom', path: ['TELEGRAM_BOT_TOKEN'], message: 'required when TELEGRAM_MODE=real' });
      } else if (!/^\d+:[\w-]{20,}$/.test(c.TELEGRAM_BOT_TOKEN)) {
        ctx.addIssue({ code: 'custom', path: ['TELEGRAM_BOT_TOKEN'], message: 'does not look like a BotFather token (123456789:AA...)' });
      }
    }
  });

export function loadConfig(env = process.env) {
  const raw = Object.fromEntries(Object.entries(env).map(([k, v]) => [k, clean(v)]));
  for (const k of Object.keys(raw)) if (raw[k] === '') delete raw[k];
  const parsed = schema.safeParse(raw);
  if (!parsed.success) {
    const msg = parsed.error.issues.map((i) => `${i.path.join('.')}: ${i.message}`).join('\n');
    throw new Error(`Invalid configuration:\n${msg}`);
  }
  return parsed.data;
}
