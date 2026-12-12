// Rule-based stand-in for Gemini (GEMINI_MODE=mock). Keywords + "mañana"/"hoy"/hour.

const norm = (s) => s.toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');

// Numbers people say out loud in "en un minuto", "dentro de cinco minutos".
const NUMBER_WORDS = {
  un: 1, una: 1, dos: 2, tres: 3, cuatro: 4, cinco: 5, seis: 6, siete: 7, ocho: 8, nueve: 9,
  diez: 10, quince: 15, veinte: 20, treinta: 30, media: 0.5, medio: 0.5,
};
const NUM = String.raw`\d+|${Object.keys(NUMBER_WORDS).join('|')}`;
const REL_RE = new RegExp(
  String.raw`\b(?:en|dentro de)\s+(${NUM})\s*(horas?|hrs?|minutos?|mins?|segundos?|segs?)\b(\s+y\s+media)?`
);

const WEEKDAYS = { domingo: 0, lunes: 1, martes: 2, miercoles: 3, jueves: 4, viernes: 5, sabado: 6 };

function zonedParts(date, tz) {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: tz,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(date);
  const g = (t) => Number(parts.find((p) => p.type === t).value);
  return { y: g('year'), m: g('month'), d: g('day'), h: g('hour'), min: g('minute'), s: g('second') };
}

/** ISO 8601 string with the zone offset for a wall-clock time in `tz`. */
export function zonedToIso(y, m, d, h, min, tz, sec = 0) {
  const wall = Date.UTC(y, m - 1, d, h, min);
  let guess = wall;
  for (let i = 0; i < 2; i++) {
    const p = zonedParts(new Date(guess), tz);
    const shown = Date.UTC(p.y, p.m - 1, p.d, p.h, p.min);
    guess += wall - shown;
  }
  const offsetMin = Math.round((wall - guess) / 60000);
  const sign = offsetMin >= 0 ? '+' : '-';
  const abs = Math.abs(offsetMin);
  const pad = (n) => String(n).padStart(2, '0');
  return `${y}-${pad(m)}-${pad(d)}T${pad(h)}:${pad(min)}:${pad(sec)}${sign}${pad(Math.floor(abs / 60))}:${pad(abs % 60)}`;
}

function addDays(y, m, d, n) {
  const dt = new Date(Date.UTC(y, m - 1, d + n));
  return { y: dt.getUTCFullYear(), m: dt.getUTCMonth() + 1, d: dt.getUTCDate(), dow: dt.getUTCDay() };
}

function detectSeverity(t) {
  const has = (...words) => words.some((w) => t.includes(w));
  if (has('si puedes', 'cuando sea', 'si me acuerdo')) {
    return ['BAJA', 'Dijiste "si puedes" o "cuando sea", así que no es algo apremiante.'];
  }
  if (has('urgente', 'muy importante', 'no se me puede olvidar', 'no se me olvide')) {
    return ['CRITICA', 'Dijiste que es urgente o muy importante.'];
  }
  if (has('medic', 'doctor', 'pastilla', 'renta', 'multa', 'tramite', 'impuesto', 'recibo de luz')) {
    return ['CRITICA', 'Es salud, dinero o un trámite con fecha, que tiene consecuencias.'];
  }
  if (has('cita', 'junta', 'reunion', 'entrega', 'dentista', 'examen', 'pagar', 'vuelo', 'entrevista')) {
    return ['ALTA', 'Es un compromiso con fecha y consecuencia clara.'];
  }
  if (has('serie', 'pelicula', 'comprar', 'jugar', 'ver ')) {
    return ['BAJA', 'Es algo opcional que no tiene consecuencia si se olvida.'];
  }
  return ['MEDIA', 'Es una tarea normal del día, sin pistas de urgencia.'];
}

const INFINITIVES = [
  [/^llamo\b/i, 'llamar'],
  [/^pago\b/i, 'pagar'],
  [/^compro\b/i, 'comprar'],
  [/^tomo\b/i, 'tomar'],
  [/^entrego\b/i, 'entregar'],
  [/^voy\b/i, 'ir'],
  [/^mando\b/i, 'mandar'],
  [/^saco\b/i, 'sacar'],
];

function buildTitle(original) {
  let s = original.trim();
  s = s.replace(/^(por favor[, ]*)?(recu[eé]rdame|recordarme|av[ií]same)\s+(que\s+)?/i, '');
  // Cut the time expression and everything after it.
  s = s.replace(
    /[,.]?\s+(hoy|ma[nñ]ana|pasado ma[nñ]ana|el\s+(lunes|martes|mi[eé]rcoles|jueves|viernes|s[aá]bado|domingo)|a las?\s+\d|(en|dentro de)\s+(\d+|un|una|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|quince|veinte|treinta|media)\s+(hora|hr|minuto|min|segundo|seg)|es (muy )?(importante|urgente)|si puedes|cuando sea).*$/i,
    ''
  );
  s = s.replace(/[,.\s]+$/, '').trim();
  if (!s) s = original.trim();
  s = s.replace(/^(tengo que|debo|necesito|hay que)\s+/i, '');
  for (const [re, inf] of INFINITIVES) s = s.replace(re, inf);
  return s.charAt(0).toUpperCase() + s.slice(1);
}

export function mockParse({ text, now, timezone }) {
  const t = norm(text);
  const nowDate = now ? new Date(now) : new Date();
  const base = zonedParts(nowDate, timezone);
  const missing = [];
  const [severity, explanation] = detectSeverity(t);
  const title = buildTitle(text);

  // Relative: "en 2 horas", "en un minuto", "dentro de 30 minutos", "en una hora y media".
  // Gives both date and time, down to the second so "en un minuto" really is one minute away.
  const rel = t.match(REL_RE);
  if (rel) {
    const n = /^\d+$/.test(rel[1]) ? Number(rel[1]) : NUMBER_WORDS[rel[1]];
    const unitMs = rel[2].startsWith('h') ? 3600000 : rel[2].startsWith('m') ? 60000 : 1000;
    const ms = n * unitMs + (rel[3] && unitMs === 3600000 ? 1800000 : 0);
    const p = zonedParts(new Date(nowDate.getTime() + ms), timezone);
    return { title, dueAt: zonedToIso(p.y, p.m, p.d, p.h, p.min, timezone, p.s), severity, explanation, missing };
  }

  // Date.
  let date = null;
  if (/\bpasado manana\b/.test(t)) date = addDays(base.y, base.m, base.d, 2);
  else if (/\bmanana\b/.test(t.replace(/de la manana/g, ''))) date = addDays(base.y, base.m, base.d, 1);
  else if (/\bhoy\b|\besta (tarde|noche|manana)\b/.test(t)) date = addDays(base.y, base.m, base.d, 0);
  else {
    for (const [name, dow] of Object.entries(WEEKDAYS)) {
      if (new RegExp(`\\b${name}\\b`).test(t)) {
        const today = addDays(base.y, base.m, base.d, 0).dow;
        let diff = (dow - today + 7) % 7;
        if (diff === 0) diff = 7; // "el sábado" = the next one
        date = addDays(base.y, base.m, base.d, diff);
        break;
      }
    }
  }

  // Time.
  let time = null;
  const m = t.match(
    /\ba las?\s+(\d{1,2})(?::(\d{2}))?\s*(y media|y cuarto)?\s*(am|pm|a\.m\.|p\.m\.)?\s*(de la (manana|tarde|noche))?/
  );
  if (m) {
    let h = Number(m[1]);
    const min = m[2] ? Number(m[2]) : m[3] === 'y media' ? 30 : m[3] === 'y cuarto' ? 15 : 0;
    const period = m[4]?.startsWith('p') ? 'tarde' : m[4]?.startsWith('a') ? 'manana' : m[6];
    if (period === 'tarde' || period === 'noche') {
      if (h < 12) h += 12;
    } else if (period === 'manana') {
      if (h === 12) h = 0;
    } else if (h >= 1 && h <= 6) h += 12; // no AM/PM: 1-6 -> afternoon, 7-11 -> morning
    if (h <= 23 && min <= 59) time = { h, min };
  } else if (/\bmediodia\b/.test(t)) time = { h: 12, min: 0 };

  if (!date) missing.push('date');
  if (!time) missing.push('time');
  const dueAt = missing.length === 0 ? zonedToIso(date.y, date.m, date.d, time.h, time.min, timezone) : null;
  return { title, dueAt, severity, explanation, missing };
}
