export const SEVERITIES = ['BAJA', 'MEDIA', 'ALTA', 'CRITICA'];
const rank = (s) => SEVERITIES.indexOf(s);

/**
 * Weighted Cohen's kappa between two ratings on the ordinal scale 0..k-1.
 * weights: 'linear' | 'quadratic'. Returns null when it is undefined (no data or no variance).
 */
export function weightedKappa(pairs, weights = 'quadratic', k = SEVERITIES.length) {
  const n = pairs.length;
  if (n === 0) return null;
  const obs = Array.from({ length: k }, () => Array(k).fill(0));
  const rowT = Array(k).fill(0);
  const colT = Array(k).fill(0);
  for (const [a, b] of pairs) {
    obs[a][b]++;
    rowT[a]++;
    colT[b]++;
  }
  const w = (i, j) => {
    const d = Math.abs(i - j) / (k - 1);
    return weights === 'linear' ? d : d * d;
  };
  let num = 0;
  let den = 0;
  for (let i = 0; i < k; i++) {
    for (let j = 0; j < k; j++) {
      num += w(i, j) * obs[i][j];
      den += (w(i, j) * rowT[i] * colT[j]) / n;
    }
  }
  if (den === 0) return null; // both raters used a single category
  return 1 - num / den;
}

/** One row per reminder, built from the raw events. */
export function buildReminders(events) {
  const byKey = new Map();
  const get = (e) => {
    const key = `${e.deviceId}:${e.reminderId}`;
    if (!byKey.has(key)) {
      byKey.set(key, {
        reminderId: e.reminderId,
        deviceId: e.deviceId,
        createdAt: null,
        inputMode: null,
        originalText: null,
        aiSeverity: null,
        finalSeverity: null,
        changedLevel: null,
        missingFields: null,
        parseLatencyMs: null,
        aiFailed: false,
        status: 'PENDIENTE',
        completedVia: null,
        alertsFired: 0,
        alertsBeforeCompletion: null,
        minutesFromDue: null,
      });
    }
    return byKey.get(key);
  };
  for (const e of events) {
    if (!e.reminderId) continue;
    const p = e.payload ?? {};
    const r = get(e);
    switch (e.type) {
      case 'reminder_created':
        r.createdAt = e.at;
        r.inputMode = p.inputMode ?? null;
        r.originalText = p.originalText ?? null;
        r.aiSeverity = SEVERITIES.includes(p.aiSeverity) ? p.aiSeverity : null;
        r.finalSeverity = SEVERITIES.includes(p.finalSeverity) ? p.finalSeverity : null;
        r.changedLevel = p.changedLevel ?? null;
        r.missingFields = Array.isArray(p.missingFields) ? p.missingFields.join('|') : p.missingFields ?? null;
        r.parseLatencyMs = p.parseLatencyMs ?? null;
        r.aiFailed = p.aiFailed === true;
        break;
      case 'level_changed':
        if (SEVERITIES.includes(p.to)) r.finalSeverity = p.to;
        break;
      case 'alert_fired':
        r.alertsFired++;
        break;
      case 'reminder_completed':
        r.status = 'COMPLETADO';
        r.completedVia = p.via ?? null;
        r.alertsBeforeCompletion = p.alertsBeforeCompletion ?? null;
        r.minutesFromDue = p.minutesFromDue ?? null;
        break;
      case 'reminder_expired':
        r.status = 'VENCIDO';
        break;
    }
  }
  // Only reminders whose creation event arrived.
  return [...byKey.values()].filter((r) => r.createdAt);
}

export function buildSummary(events) {
  const reminders = buildReminders(events);
  const paired = reminders.filter((r) => !r.aiFailed && r.aiSeverity && r.finalSeverity);
  const pairs = paired.map((r) => [rank(r.finalSeverity), rank(r.aiSeverity)]);
  const matrix = Array.from({ length: 4 }, () => Array(4).fill(0)); // rows: user, cols: AI
  for (const [u, a] of pairs) matrix[u][a]++;
  const agree = pairs.filter(([u, a]) => u === a).length;
  const latencies = reminders.map((r) => r.parseLatencyMs).filter((x) => typeof x === 'number');
  const count = (arr, f) => arr.reduce((m, x) => ((m[f(x)] = (m[f(x)] ?? 0) + 1), m), {});
  return {
    devices: new Set(events.map((e) => e.deviceId)).size,
    events: events.length,
    reminders: reminders.length,
    paired: paired.length,
    aiErrors: reminders.filter((r) => r.aiFailed).length,
    exactAgreement: pairs.length ? agree / pairs.length : null,
    kappaLinear: weightedKappa(pairs, 'linear'),
    kappaQuadratic: weightedKappa(pairs, 'quadratic'),
    severities: SEVERITIES,
    confusion: matrix,
    avgParseLatencyMs: latencies.length ? latencies.reduce((a, b) => a + b, 0) / latencies.length : null,
    byStatus: count(reminders, (r) => r.status),
    byInputMode: count(reminders, (r) => r.inputMode ?? 'N/A'),
    completedVia: count(reminders.filter((r) => r.completedVia), (r) => r.completedVia),
    eventsByType: count(events, (e) => e.type),
  };
}

const csvCell = (v) => {
  if (v === null || v === undefined) return '';
  let s = String(v);
  // Neutralize spreadsheet formulas in user-provided text.
  if (/^[=+\-@\t\r]/.test(s)) s = `'${s}`;
  return /[",\n\r]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
};
const toCsv = (cols, rows) =>
  [cols.join(','), ...rows.map((r) => cols.map((c) => csvCell(r[c])).join(','))].join('\n') + '\n';

export function remindersCsv(events) {
  const rows = buildReminders(events).map((r) => ({
    reminder_id: r.reminderId,
    device_id: r.deviceId,
    created_at: r.createdAt,
    input_mode: r.inputMode,
    original_text: r.originalText,
    ai_severity: r.aiSeverity,
    ai_severity_num: r.aiSeverity ? rank(r.aiSeverity) + 1 : '',
    final_severity: r.finalSeverity,
    final_severity_num: r.finalSeverity ? rank(r.finalSeverity) + 1 : '',
    changed_level: r.changedLevel,
    missing_fields: r.missingFields,
    parse_latency_ms: r.parseLatencyMs,
    status: r.status,
    completed_via: r.completedVia,
    alerts_fired: r.alertsFired,
    alerts_before_completion: r.alertsBeforeCompletion,
    minutes_from_due: r.minutesFromDue,
  }));
  return toCsv(Object.keys(rows[0] ?? { reminder_id: 1, device_id: 1, created_at: 1 }), rows);
}

export function eventsCsv(events) {
  return toCsv(
    ['device_id', 'local_id', 'reminder_id', 'type', 'at', 'payload'],
    events.map((e) => ({
      device_id: e.deviceId,
      local_id: e.localId,
      reminder_id: e.reminderId,
      type: e.type,
      at: e.at,
      payload: JSON.stringify(e.payload),
    }))
  );
}
