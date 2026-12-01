import Database from 'better-sqlite3';
import fs from 'node:fs';
import path from 'node:path';

const migrations = [
  `CREATE TABLE devices (
     device_id TEXT PRIMARY KEY,
     phone TEXT,
     verified INTEGER NOT NULL DEFAULT 0,
     opted_out INTEGER NOT NULL DEFAULT 0,
     created_at INTEGER NOT NULL
   );
   CREATE TABLE verifications (
     phone TEXT PRIMARY KEY,
     device_id TEXT NOT NULL,
     code_hash TEXT NOT NULL,
     expires_at INTEGER NOT NULL,
     attempts INTEGER NOT NULL DEFAULT 0
   );
   CREATE TABLE reminders (
     id TEXT PRIMARY KEY,
     device_id TEXT NOT NULL,
     title TEXT NOT NULL,
     due_at INTEGER NOT NULL,
     status TEXT NOT NULL DEFAULT 'PENDIENTE',
     completed_at INTEGER
   );
   CREATE TABLE sends (
     id INTEGER PRIMARY KEY AUTOINCREMENT,
     reminder_id TEXT NOT NULL REFERENCES reminders(id) ON DELETE CASCADE,
     send_at INTEGER NOT NULL,
     state TEXT NOT NULL DEFAULT 'PENDIENTE',
     sent_at INTEGER,
     wa_message_id TEXT,
     error TEXT,
     attempts INTEGER NOT NULL DEFAULT 0
   );
   CREATE INDEX idx_sends_pending ON sends(state, send_at);
   CREATE INDEX idx_devices_phone ON devices(phone);`,
];

export function openDb(dbPath) {
  if (dbPath !== ':memory:') fs.mkdirSync(path.dirname(path.resolve(dbPath)), { recursive: true });
  const db = new Database(dbPath);
  db.pragma('journal_mode = WAL');
  db.pragma('foreign_keys = ON');
  const version = db.pragma('user_version', { simple: true });
  for (let i = version; i < migrations.length; i++) {
    db.transaction(() => {
      db.exec(migrations[i]);
      db.pragma(`user_version = ${i + 1}`);
    })();
  }
  return db;
}
