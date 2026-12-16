// Shared helpers used by the popup, options page, blocked page and background worker.
import { parseLicense, isActive } from "./license.js";

export const DEFAULTS = {
  sites: [], alwaysOn: false, session: null, account: null, stats: { day: "", resisted: 0 },
  // v1.1
  keywords: [], adultFilter: false, gamblingFilter: false, shortsBlock: false,
  schedules: [], allowMode: false, allowlist: [], license: null, history: {}
};

// Quotes chosen for having a reliable source. Commonly misattributed quotes are left out on purpose.
export const QUOTES = [
  { text: "Education is the passport to the future, for tomorrow belongs to those who prepare for it today.", author: "Malcolm X", source: "Speech at the founding rally of the OAAU, 1964" },
  { text: "Education is the most powerful weapon which you can use to change the world.", author: "Nelson Mandela", source: "Speech in Johannesburg, 2003" },
  { text: "After climbing a great hill, one only finds that there are many more hills to climb.", author: "Nelson Mandela", source: "Long Walk to Freedom" },
  { text: "I've missed more than 9000 shots in my career. I've lost almost 300 games. 26 times, I've been trusted to take the game winning shot and missed. I've failed over and over and over again in my life. And that is why I succeed.", author: "Michael Jordan", source: "Nike advertisement, 1997" },
  { text: "I can accept failure, everyone fails at something. But I can't accept not trying.", author: "Michael Jordan", source: "I Can't Accept Not Trying, 1994" },
  { text: "You are in danger of living a life so comfortable and soft, that you will die without ever realizing your true potential.", author: "David Goggins", source: "Can't Hurt Me, 2018" },
  { text: "The most important conversations you'll ever have are the ones you'll have with yourself.", author: "David Goggins", source: "Can't Hurt Me, 2018" },
  { text: "Be so good they can't ignore you.", author: "Steve Martin", source: "Interview on The Charlie Rose Show" },
  { text: "Genius is one per cent inspiration and ninety-nine per cent perspiration.", author: "Thomas Edison", source: "Quoted in Harper's Monthly, 1932" },
  { text: "Dream, dream, dream. Dreams transform into thoughts and thoughts result in action.", author: "A. P. J. Abdul Kalam", source: "Ignited Minds, 2002" },
  { text: "Arise, awake, and stop not till the goal is reached.", author: "Swami Vivekananda", source: "Lectures from Colombo to Almora" }
];

export function randomQuote(minLength = 0) {
  const pool = QUOTES.filter(q => q.text.length >= minLength);
  return pool[Math.floor(Math.random() * pool.length)];
}

// Loose comparison so a typed quote matches regardless of case, punctuation and spacing.
export function sameText(a, b) {
  const n = s => (s || "").toLowerCase().replace(/[’']/g, "").replace(/[^a-z0-9]+/g, " ").trim();
  return n(a) === n(b) && n(a).length > 0;
}

export function normalizeDomain(input) {
  let s = (input || "").trim().toLowerCase();
  if (!s) return null;
  if (!/^[a-z]+:\/\//.test(s)) s = "http://" + s;
  try {
    const host = new URL(s).hostname.replace(/^www\./, "");
    if (!host.includes(".") || !/^[a-z0-9.-]+$/.test(host)) return null;
    return host;
  } catch { return null; }
}

export async function getState() {
  const s = await chrome.storage.local.get(DEFAULTS);
  if (s.session && s.session.endsAt <= Date.now()) s.session = null;
  s.lic = s.license ? await parseLicense(s.license) : null;
  s.pro = isActive(s.lic);
  return s;
}

// Schedules are Pro. Each is { days: [0-6, Sunday = 0], start, end } in minutes after midnight.
// An end before the start runs past midnight into the next day.
export function scheduleActive(state, now = new Date()) {
  if (!state.pro) return false;
  const day = now.getDay(), mins = now.getHours() * 60 + now.getMinutes();
  const prev = (day + 6) % 7;
  return (state.schedules || []).some(s => s.start < s.end
    ? s.days.includes(day) && mins >= s.start && mins < s.end
    : (s.days.includes(day) && mins >= s.start) || (s.days.includes(prev) && mins < s.end));
}

export const isBlocking = (state) => state.alwaysOn || !!state.session || scheduleActive(state);
export const isNuclear = (state) => !!(state.session && state.session.mode === "nuclear");

// Local account: the password is stored only as a salted PBKDF2 hash.
const enc = new TextEncoder();
const toHex = buf => [...new Uint8Array(buf)].map(b => b.toString(16).padStart(2, "0")).join("");
const fromHex = hex => new Uint8Array(hex.match(/../g).map(h => parseInt(h, 16)));

async function derive(password, saltBytes) {
  const key = await crypto.subtle.importKey("raw", enc.encode(password), "PBKDF2", false, ["deriveBits"]);
  return toHex(await crypto.subtle.deriveBits({ name: "PBKDF2", hash: "SHA-256", salt: saltBytes, iterations: 150000 }, key, 256));
}

export async function createAccount(username, password) {
  const salt = crypto.getRandomValues(new Uint8Array(16));
  const account = { username: username.trim(), salt: toHex(salt), hash: await derive(password, salt) };
  await chrome.storage.local.set({ account });
}

export async function checkLogin(account, username, password) {
  if (!account || username.trim() !== account.username) return false;
  return (await derive(password, fromHex(account.salt))) === account.hash;
}

// Local calendar date, so the day rolls over at the user's midnight.
export function dayKey(d = new Date()) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}
export const today = () => dayKey();

// Daily history: { "YYYY-MM-DD": { f: focus minutes, r: times pulled back } }, last 120 days.
export async function bumpDay(field, n = 1) {
  const { history = {} } = await chrome.storage.local.get("history");
  const k = today();
  history[k] = { f: 0, r: 0, ...history[k] };
  history[k][field] += n;
  const keep = Object.keys(history).sort().slice(-120);
  await chrome.storage.local.set({ history: Object.fromEntries(keep.map(d => [d, history[d]])) });
}

export function dayStats(history, offset = 0) {
  const d = new Date(); d.setDate(d.getDate() - offset);
  return { day: dayKey(d), f: 0, r: 0, ...(history || {})[dayKey(d)] };
}

// Consecutive days with at least one focus minute, counting today if it already has one.
export function streak(history) {
  let n = 0, i = dayStats(history, 0).f > 0 ? 0 : 1;
  while (dayStats(history, i).f > 0) { n++; i++; }
  return n;
}

export const fmtMinutes = (m) => m >= 60 ? `${Math.floor(m / 60)}h${m % 60 ? ` ${m % 60}m` : ""}` : `${m}m`;
