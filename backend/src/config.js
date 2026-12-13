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
    WHATSAPP_MODE: z.enum(['real', 'mock']).default('mock'),
    WHATSAPP_TOKEN: z.string().default(''),
    WHATSAPP_PHONE_NUMBER_ID: z.string().default(''),
    WHATSAPP_APP_SECRET: z.string().default(''),
    WHATSAPP_VERIFY_TOKEN: z.string().default(''),
    // Graph API version used for WhatsApp. v19.0 was retired; v26.0 is current (Jul 2026).
    WHATSAPP_API_VERSION: z.string().regex(/^v\d+\.\d+$/, 'must look like v26.0').default('v26.0'),
    // WhatsApp Business Account id (only used by `npm run meta:check` to look at template status)
    WHATSAPP_WABA_ID: z.string().default(''),
    WHATSAPP_TEMPLATE_REMINDER: z.string().default('recordatorio_avisame'),
    WHATSAPP_TEMPLATE_CODE: z.string().default('codigo_avisame'),
    WHATSAPP_TEMPLATE_LANG: z.string().default('es_MX'),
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
    if (c.WHATSAPP_MODE === 'real') {
      for (const k of ['WHATSAPP_TOKEN', 'WHATSAPP_PHONE_NUMBER_ID', 'WHATSAPP_APP_SECRET', 'WHATSAPP_VERIFY_TOKEN']) {
        if (!c[k]) ctx.addIssue({ code: 'custom', path: [k], message: 'required when WHATSAPP_MODE=real' });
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
