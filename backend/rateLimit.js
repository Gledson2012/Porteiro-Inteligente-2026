const RATE_LIMIT_WINDOW_MS = 15 * 60 * 1000;
const MAX_TRACKED_IPS = 10_000;

function positiveIntEnv(name, fallback) {
  const parsed = Number.parseInt(process.env[name] ?? '', 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback;
}

function cleanupRateLimitEntries(store, now, windowMs) {
  for (const [key, entry] of store) {
    if (now - entry.startedAt >= windowMs) store.delete(key);
  }
  if (store.size <= MAX_TRACKED_IPS) return;

  const oldest = [...store.entries()]
    .sort((left, right) => left[1].startedAt - right[1].startedAt)
    .slice(0, store.size - MAX_TRACKED_IPS);
  for (const [key] of oldest) store.delete(key);
}

function createIpRateLimit({ maxAttempts, message, windowMs = RATE_LIMIT_WINDOW_MS }) {
  const store = new Map();
  return (req, res, next) => {
    const key = req.ip || req.socket.remoteAddress || 'unknown';
    const now = Date.now();
    cleanupRateLimitEntries(store, now, windowMs);
    const current = store.get(key);
    if (!current || now - current.startedAt >= windowMs) {
      store.set(key, { startedAt: now, count: 1 });
      return next();
    }
    if (current.count >= maxAttempts) {
      res.setHeader('Retry-After', Math.ceil((windowMs - (now - current.startedAt)) / 1000));
      return res.status(429).json({ error: message });
    }
    current.count += 1;
    return next();
  };
}

module.exports = {
  positiveIntEnv,
  createIpRateLimit
};
