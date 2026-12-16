#!/usr/bin/env node
// Make a SharpenFocus Pro license key.
//   node issue.mjs --key path/to/license-private-key.json --email buyer@example.com --plan year [--student]
// Plans: month (31 days), year (366 days), life (never expires), or --days N.
// Create a new key pair with: node issue.mjs --new-keypair path/to/license-private-key.json
import { readFileSync, writeFileSync, existsSync } from "node:fs";

const args = process.argv.slice(2);
const opt = (name) => { const i = args.indexOf("--" + name); return i >= 0 ? args[i + 1] : undefined; };
const flag = (name) => args.includes("--" + name);
const { subtle } = globalThis.crypto;
const b64u = (bytes) => Buffer.from(bytes).toString("base64url");
const PLAN_DAYS = { month: 31, year: 366, life: 0 };

export async function issueKey(privateJwk, { email, plan, days, student = false, now = Date.now() }) {
  const key = await subtle.importKey("jwk", privateJwk, { name: "ECDSA", namedCurve: "P-256" }, false, ["sign"]);
  const d = days ?? PLAN_DAYS[plan];
  if (d === undefined) throw new Error(`Unknown plan "${plan}". Use month, year, life or --days N.`);
  const payload = { v: 1, p: plan, e: email || "", x: d ? now + d * 86400000 : 0, s: student ? 1 : 0, i: b64u(crypto.getRandomValues(new Uint8Array(4))), t: now };
  const body = b64u(Buffer.from(JSON.stringify(payload)));
  const sig = await subtle.sign({ name: "ECDSA", hash: "SHA-256" }, key, new TextEncoder().encode(body));
  return { key: `SF1-${body}.${b64u(new Uint8Array(sig))}`, payload };
}

async function main() {
  if (opt("new-keypair")) {
    const out = opt("new-keypair");
    if (existsSync(out)) throw new Error(`${out} already exists. Refusing to overwrite your private key.`);
    const kp = await subtle.generateKey({ name: "ECDSA", namedCurve: "P-256" }, true, ["sign", "verify"]);
    writeFileSync(out, JSON.stringify(await subtle.exportKey("jwk", kp.privateKey), null, 2));
    const { kty, crv, x, y } = await subtle.exportKey("jwk", kp.publicKey);
    console.log(`Private key saved to ${out}. Keep it secret and backed up.\nPaste this into LICENSE_PUBLIC_KEY in focus-blocker-extension/config.js:\n`);
    console.log(JSON.stringify({ kty, crv, x, y }, null, 2));
    return;
  }
  const keyPath = opt("key"), email = opt("email"), plan = opt("plan") || (opt("days") ? "custom" : undefined);
  if (!keyPath || !plan) {
    console.log("Usage: node issue.mjs --key license-private-key.json --email buyer@example.com --plan month|year|life [--student] [--days N]");
    process.exit(1);
  }
  const { key, payload } = await issueKey(JSON.parse(readFileSync(keyPath, "utf8")), {
    email, plan, days: opt("days") ? Number(opt("days")) : undefined, student: flag("student")
  });
  console.log(`\n${key}\n`);
  console.log(`Plan: ${plan}${payload.s ? " (student)" : ""} · ${payload.x ? "expires " + new Date(payload.x).toDateString() : "lifetime"} · ${email || "no email"}`);
}

if (import.meta.url === `file://${process.argv[1]}`) main().catch(e => { console.error(e.message); process.exit(1); });
