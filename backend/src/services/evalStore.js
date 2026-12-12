import pg from 'pg';

const SCHEMA = [
`
CREATE TABLE IF NOT EXISTS eval_events (
  device_id   TEXT        NOT NULL,
  local_id    BIGINT      NOT NULL,
  reminder_id TEXT,
  type        TEXT        NOT NULL,
  at          TIMESTAMPTZ NOT NULL,
  payload     JSONB       NOT NULL DEFAULT '{}'::jsonb,
  received_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (device_id, local_id)
);`,
`CREATE INDEX IF NOT EXISTS idx_eval_events_type ON eval_events (type);`,
`CREATE INDEX IF NOT EXISTS idx_eval_events_reminder ON eval_events (device_id, reminder_id);
`,
];

const defaultPool = (connectionString) =>
  new pg.Pool({
    connectionString,
    ssl: /sslmode=require/.test(connectionString) ? { rejectUnauthorized: false } : undefined,
  });

/**
 * Store interface: init(), insertEvents(deviceId, events) -> accepted, listEvents() -> rows.
 * Row shape: { deviceId, localId, reminderId, type, at (ISO string), payload (object) }.
 */
export function createPgEvalStore(connectionString, pool = defaultPool(connectionString)) {
  return {
    async init() {
      for (const statement of SCHEMA) await pool.query(statement);
    },
    async insertEvents(deviceId, events) {
      if (events.length === 0) return 0;
      // Idempotent: the app re-sends after a network failure, so duplicates are ignored.
      const res = await pool.query(
        `INSERT INTO eval_events (device_id, local_id, reminder_id, type, at, payload)
         SELECT $1, e.local_id, e.reminder_id, e.type, to_timestamp(e.at / 1000.0), e.payload
         FROM jsonb_to_recordset($2::jsonb)
           AS e(local_id bigint, reminder_id text, type text, at bigint, payload jsonb)
         ON CONFLICT (device_id, local_id) DO NOTHING`,
        [
          deviceId,
          JSON.stringify(
            events.map((e) => ({
              local_id: e.localId,
              reminder_id: e.reminderId ?? null,
              type: e.type,
              at: e.at,
              payload: e.payload,
            }))
          ),
        ]
      );
      return res.rowCount;
    },
    async listEvents() {
      const { rows } = await pool.query(
        `SELECT device_id, local_id, reminder_id, type, at, payload FROM eval_events ORDER BY at, local_id`
      );
      return rows.map((r) => ({
        deviceId: r.device_id,
        localId: Number(r.local_id),
        reminderId: r.reminder_id,
        type: r.type,
        at: r.at.toISOString(),
        payload: r.payload,
      }));
    },
    close: () => (pool.end ? pool.end() : pool.close()),
  };
}

/** In-memory store with the same interface, for tests. */
export function createMemoryEvalStore() {
  const rows = new Map();
  return {
    async init() {},
    async insertEvents(deviceId, events) {
      let n = 0;
      for (const e of events) {
        const key = `${deviceId}:${e.localId}`;
        if (rows.has(key)) continue;
        rows.set(key, {
          deviceId,
          localId: e.localId,
          reminderId: e.reminderId ?? null,
          type: e.type,
          at: new Date(e.at).toISOString(),
          payload: e.payload,
        });
        n++;
      }
      return n;
    },
    async listEvents() {
      return [...rows.values()].sort((a, b) => a.at.localeCompare(b.at) || a.localId - b.localId);
    },
    close: async () => {},
  };
}
