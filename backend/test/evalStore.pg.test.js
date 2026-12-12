import { describe, it, expect } from 'vitest';
import { PGlite } from '@electric-sql/pglite';
import { createPgEvalStore } from '../src/services/evalStore.js';

// PGlite is real PostgreSQL (WASM), so this runs the exact SQL used in production.
describe('PostgreSQL eval store', () => {
  const ev = (localId, extra = {}) => ({
    localId, reminderId: 'r1', type: 'alert_fired', at: 1_800_000_000_000 + localId * 1000,
    payload: { alertType: 'ALARM', index: 1 }, ...extra,
  });

  it('creates the schema twice without failing', async () => {
    const store = createPgEvalStore('unused', new PGlite());
    await store.init();
    await store.init();
  });

  it('stores events, ignores duplicates and reads them back in order', async () => {
    const store = createPgEvalStore('unused', new PGlite());
    await store.init();
    expect(await store.insertEvents('dev-1', [ev(2), ev(1, { reminderId: null })])).toBe(2);
    expect(await store.insertEvents('dev-1', [ev(1), ev(3)])).toBe(1);
    // the same localId on another device is a different event
    expect(await store.insertEvents('dev-2', [ev(1)])).toBe(1);
    const rows = await store.listEvents();
    expect(rows).toHaveLength(4);
    const first = rows.find((r) => r.deviceId === 'dev-1' && r.localId === 1);
    expect(first).toMatchObject({ reminderId: null, type: 'alert_fired', at: '2027-01-15T08:00:01.000Z', payload: { alertType: 'ALARM', index: 1 } });
  });

  it('keeps quotes and unicode in the payload', async () => {
    const store = createPgEvalStore('unused', new PGlite());
    await store.init();
    await store.insertEvents('dev-1', [ev(1, { payload: { originalText: 'Recuérdame "pagar" la renta ñ' } })]);
    expect((await store.listEvents())[0].payload.originalText).toBe('Recuérdame "pagar" la renta ñ');
  });
});
