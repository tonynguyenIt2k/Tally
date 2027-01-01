const DEVICE_TOKEN_KEY = 'tally-device-token-v1';

function fallbackHashHex(input: string): string {
  // Deterministic 64-bit-ish dual FNV-1a mix for environments without SubtleCrypto
  let h1 = 0x811c9dc5;
  let h2 = 0x01000193;
  for (let i = 0; i < input.length; i += 1) {
    const c = input.charCodeAt(i);
    h1 ^= c;
    h1 = Math.imul(h1, 0x01000193);
    h2 ^= c + i;
    h2 = Math.imul(h2, 0x85ebca6b);
  }
  const p1 = (h1 >>> 0).toString(16).padStart(8, '0');
  const p2 = (h2 >>> 0).toString(16).padStart(8, '0');
  return `${p1}${p2}${p1.split('').reverse().join('')}${p2.split('').reverse().join('')}`;
}

async function sha256Hex(input: string): Promise<string> {
  try {
    if (typeof crypto !== 'undefined' && crypto.subtle) {
      const data = new TextEncoder().encode(input);
      const buf = await crypto.subtle.digest('SHA-256', data);
      return Array.from(new Uint8Array(buf))
        .map((b) => b.toString(16).padStart(2, '0'))
        .join('')
        .slice(0, 40);
    }
  } catch {
    // Fallback below
  }
  return fallbackHashHex(input);
}

function readStableBrowserSignals(): string {
  try {
    const nav = typeof navigator !== 'undefined' ? navigator : null;
    const scr = typeof screen !== 'undefined' ? screen : null;
    const tz =
      typeof Intl !== 'undefined'
        ? Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'
        : 'UTC';
    return [
      nav?.platform || '',
      nav?.userAgent?.replace(/\d+\.\d+/g, 'x') || '',
      nav?.hardwareConcurrency || 0,
      scr ? `${scr.width}x${scr.height}x${scr.colorDepth}` : '',
      tz,
    ].join('|');
  } catch {
    return 'web-default';
  }
}

function getOrCreateLocalToken(): string {
  try {
    const existing = localStorage.getItem(DEVICE_TOKEN_KEY);
    if (existing && /^[a-zA-Z0-9_-]{8,64}$/.test(existing)) {
      return existing;
    }
    const rand =
      typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
        ? crypto.randomUUID().replace(/-/g, '')
        : `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 14)}`;
    const token = `tok_${rand}`.slice(0, 48);
    localStorage.setItem(DEVICE_TOKEN_KEY, token);
    return token;
  } catch {
    return 'tok_fallback';
  }
}

let cachedDeviceId: string | null = null;

/**
 * Computes a stable, non-PII device identifier for anti-multi-account trial enforcement.
 * Combines stable hardware/browser signals with a persisted device token hashed via SHA-256.
 * Always matches ^[a-zA-Z0-9_-]{8,128}$.
 */
export async function getWebDeviceId(): Promise<string> {
  if (cachedDeviceId) return cachedDeviceId;
  const signals = readStableBrowserSignals();
  const token = getOrCreateLocalToken();
  const hash = await sha256Hex(`tally-dev-v1::${signals}::${token}`);
  cachedDeviceId = `web_${hash}`.slice(0, 64);
  return cachedDeviceId;
}
