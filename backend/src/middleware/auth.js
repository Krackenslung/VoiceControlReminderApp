import crypto from 'node:crypto';

function safeEqual(a, b) {
  const ab = Buffer.from(String(a ?? ''));
  const bb = Buffer.from(String(b ?? ''));
  return ab.length === bb.length && crypto.timingSafeEqual(ab, bb);
}

const DEVICE_RE = /^[0-9a-zA-Z-]{8,64}$/;

/** Checks X-App-Key and X-Device-Id, and registers the device on first contact. */
export function auth(config, db) {
  const upsert = db.prepare(
    `INSERT INTO devices (device_id, created_at) VALUES (?, ?) ON CONFLICT(device_id) DO NOTHING`
  );
  return (req, res, next) => {
    if (!safeEqual(req.get('X-App-Key'), config.APP_API_KEY)) {
      return res.status(401).json({ error: 'UNAUTHORIZED' });
    }
    const deviceId = req.get('X-Device-Id');
    if (!deviceId || !DEVICE_RE.test(deviceId)) {
      return res.status(400).json({ error: 'DEVICE_ID_REQUIRED' });
    }
    upsert.run(deviceId, Date.now());
    req.deviceId = deviceId;
    next();
  };
}
