import { z } from 'zod';

export const SEVERITIES = ['BAJA', 'MEDIA', 'ALTA', 'CRITICA'];

// ISO 8601 with an explicit offset or Z.
const ISO_WITH_ZONE = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(:\d{2}(\.\d+)?)?(Z|[+-]\d{2}:\d{2})$/;

export const parseResultSchema = z
  .object({
    title: z.string().trim().min(1).max(120),
    dueAt: z
      .string()
      .regex(ISO_WITH_ZONE)
      .refine((s) => !Number.isNaN(Date.parse(s)), 'invalid date')
      .nullable(),
    severity: z.enum(SEVERITIES),
    explanation: z.string().trim().min(1).max(140),
    missing: z.array(z.enum(['date', 'time'])),
  })
  .superRefine((r, ctx) => {
    if (r.missing.length > 0 && r.dueAt !== null) {
      ctx.addIssue({ code: 'custom', path: ['dueAt'], message: 'dueAt must be null when something is missing' });
    }
    if (r.missing.length === 0 && r.dueAt === null) {
      ctx.addIssue({ code: 'custom', path: ['dueAt'], message: 'dueAt required when nothing is missing' });
    }
  });

/** JSON schema sent to Gemini as responseSchema. */
export const geminiResponseSchema = {
  type: 'OBJECT',
  properties: {
    title: { type: 'STRING', description: 'Título corto en infinitivo, sin "recuérdame".' },
    dueAt: {
      type: 'STRING',
      nullable: true,
      description: 'ISO 8601 con zona horaria, o null si falta la fecha o la hora.',
    },
    severity: { type: 'STRING', enum: SEVERITIES },
    explanation: { type: 'STRING', description: 'Una oración en español, máximo 140 caracteres.' },
    missing: { type: 'ARRAY', items: { type: 'STRING', enum: ['date', 'time'] } },
  },
  required: ['title', 'dueAt', 'severity', 'explanation', 'missing'],
  propertyOrdering: ['title', 'dueAt', 'severity', 'explanation', 'missing'],
};

export const requestSchema = z.object({
  text: z.string().trim().min(1).max(1000),
  now: z
    .string()
    .refine((s) => !Number.isNaN(Date.parse(s)))
    .optional(),
  timezone: z
    .string()
    .refine((tz) => {
      try {
        new Intl.DateTimeFormat('en', { timeZone: tz });
        return true;
      } catch {
        return false;
      }
    })
    .optional(),
});
