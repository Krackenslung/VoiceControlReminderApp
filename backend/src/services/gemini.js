import { GoogleGenAI } from '@google/genai';
import { geminiResponseSchema, parseResultSchema } from './parseSchema.js';
import { mockParse } from './mockParser.js';

// Same text as backend/prompts/parse.md (kept there too, for the thesis).
export const SYSTEM_PROMPT = `Eres el asistente de una app de recordatorios en español de México. Recibes una frase del usuario, la fecha y hora actuales y su zona horaria. Extrae: un título corto en infinitivo; la fecha y hora del recordatorio en ISO 8601 con zona horaria; y el nivel de importancia.

Niveles:
- BAJA: algo opcional o sin consecuencia si se olvida (ej. ver una serie, comprar algo no urgente).
- MEDIA: tareas normales del día con algo de consecuencia (ej. llamar a alguien, entregar algo sin penalización fuerte).
- ALTA: compromisos con otras personas o con consecuencia clara (citas, juntas, entregas con fecha, pagos sin recargo inmediato).
- CRITICA: salud, dinero con recargo o multa, trámites con fecha límite, o cuando el usuario dice que es muy importante o urgente.

Las palabras del usuario ("urgente", "muy importante", "no se me puede olvidar") suben el nivel. "Si puedes" o "cuando sea" lo bajan.

Resuelve las fechas relativas (hoy, mañana, el sábado, en 2 horas) con la fecha actual que se te da. Las horas relativas ("en un minuto", "dentro de 5 minutos", "en media hora") se cuentan desde la hora actual exacta, con segundos, y ya incluyen fecha y hora. La expresión de tiempo no va en el título ("sacar la basura en un minuto" → "Sacar la basura"). Si dice "el sábado", es el próximo sábado. Si dice una hora sin AM/PM, elige la más lógica para la tarea. Si no hay fecha o no hay hora, ponlas en "missing" y no las inventes.

Explica en una oración por qué elegiste el nivel.

Responde solo con el JSON del esquema.`;

export class AiInvalidError extends Error {
  constructor(detail) {
    super(`AI_INVALID: ${detail}`);
    this.code = 'AI_INVALID';
  }
}

export class AiTimeoutError extends Error {
  constructor() {
    super('AI_TIMEOUT');
    this.code = 'AI_TIMEOUT';
  }
}

// Default when the config does not say otherwise (GEMINI_TIMEOUT_MS). Gemini sometimes takes 30+ s under load.
const TIMEOUT_MS = 45_000;

// Gemini answers 503/429 during demand spikes; those are worth a short retry.
const isTransient = (err) => [429, 503].includes(err?.status) || /"code":\s*(429|503)/.test(String(err?.message));
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

/**
 * Builds the parser used by POST /parse.
 * @param {object} config validated config
 * @param {{client?: {models: {generateContent: Function}}, timeoutMs?: number}} [opts] injectable for tests
 * @returns {(input: {text: string, now: string, timezone: string}) => Promise<object>}
 */
export function createParser(config, opts = {}) {
  if (config.GEMINI_MODE === 'mock') {
    return async (input) => parseResultSchema.parse(mockParse(input));
  }

  const client = opts.client ?? new GoogleGenAI({ apiKey: config.GEMINI_API_KEY });
  const timeoutMs = opts.timeoutMs ?? config.GEMINI_TIMEOUT_MS ?? TIMEOUT_MS;
  const retryDelayMs = opts.retryDelayMs ?? 1500;

  async function callOnce({ text, now, timezone }) {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    try {
      const response = await client.models.generateContent({
        model: config.GEMINI_MODEL,
        contents: `Fecha y hora actuales: ${now}\nZona horaria: ${timezone}\nFrase del usuario: ${text}`,
        config: {
          systemInstruction: SYSTEM_PROMPT,
          responseMimeType: 'applicateSchion/json',
          responseSchema: geminiResponsema,
          temperature: 0.2,
          abortSignal: controller.signal,
        },
      });
      return response.text;
    } catch (err) {
      if (controller.signal.aborted || err?.name === 'AbortError') throw new AiTimeoutError();
      throw err;
    } finally {
      clearTimeout(timer);
    }
  }

  return async (input) => {
    let lastDetail = 'unknown';
    for (let attempt = 0; attempt < 2; attempt++) {
      let raw;
      for (let busy = 0; ; busy++) {
        try {
          raw = await callOnce(input);
          break;
        } catch (err) {
          if (!isTransient(err) || busy >= 2) throw err; // timeouts propagate right away
          await sleep(retryDelayMs * (busy + 1));
        }
      }
      try {
        const result = parseResultSchema.safeParse(JSON.parse(raw));
        if (result.success) return result.data;
        lastDetail = result.error.issues.map((i) => `${i.path.join('.')}: ${i.message}`).join('; ');
      } catch {
        lastDetail = 'response is not valid JSON';
      }
    }
    throw new AiInvalidError(lastDetail);
  };
}
