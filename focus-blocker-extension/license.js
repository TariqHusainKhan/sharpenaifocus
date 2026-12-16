// Offline license check. A key is "SF1-<payload>.<signature>", both base64url.
// The payload is signed with an ECDSA P-256 private key that only the seller holds;
// the extension carries just the public key, so it can verify keys but never mint them.
import { LICENSE_PUBLIC_KEY } from "./config.js";

const b64uToBytes = (s) => {
  const b = atob(s.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((s.length + 3) % 4));
  return Uint8Array.from(b, c => c.charCodeAt(0));
};

let keyPromise = null;
const publicKey = () => keyPromise ||= crypto.subtle.importKey(
  "jwk", LICENSE_PUBLIC_KEY, { name: "ECDSA", namedCurve: "P-256" }, false, ["verify"]);

const cache = new Map();

// Returns the license details if the key's signature is valid, otherwise null.
// Expiry is checked separately by isActive so an expired key can still be shown.
export async function parseLicense(raw) {
  const key = (raw || "").replace(/\s+/g, "");
  if (cache.has(key)) return cache.get(key);
  let result = null;
  try {
    const m = key.match(/^SF1-([A-Za-z0-9_-]+)\.([A-Za-z0-9_-]+)$/);
    if (m) {
      const ok = await crypto.subtle.verify({ name: "ECDSA", hash: "SHA-256" }, await publicKey(),
        b64uToBytes(m[2]), new TextEncoder().encode(m[1]));
      if (ok) {
        const p = JSON.parse(new TextDecoder().decode(b64uToBytes(m[1])));
        result = { key, plan: p.p, email: p.e || "", expires: p.x || 0, student: !!p.s, id: p.i || "" };
      }
    }
  } catch { result = null; }
  cache.set(key, result);
  return result;
}

export const isActive = (lic, now = Date.now()) => !!lic && (!lic.expires || lic.expires > now);
