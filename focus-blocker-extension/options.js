import { getState, isBlocking, normalizeDomain, dayStats, streak, fmtMinutes } from "./shared.js";
import { cleanKeyword } from "./rules.js";
import { parseLicense, isActive } from "./license.js";
import { guarded, alertBox } from "./unlock.js";
import { PLANS, STUDENT_PLANS, CURRENCY, FALLBACK_PAY_URL, FREE_LIMITS } from "./config.js";

const $ = (id) => document.getElementById(id);
const set = (obj) => chrome.storage.local.set(obj);
const DAY_NAMES = ["S", "M", "T", "W", "T", "F", "S"];
const DAY_LONG = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];
let state = null;
let pickedDays = [1, 2, 3, 4, 5];

const toMin = (t) => { const [h, m] = t.split(":").map(Number); return h * 60 + m; };
const toTime = (m) => `${String(Math.floor(m / 60)).padStart(2, "0")}:${String(m % 60).padStart(2, "0")}`;
const showErr = (id, msg) => { $(id).textContent = msg || ""; $(id).hidden = !msg; };
const date = (ms) => new Date(ms).toLocaleDateString(undefined, { day: "numeric", month: "short", year: "numeric" });

function goPro() {
  $("pro").scrollIntoView({ behavior: "smooth" });
  $("pro").animate([{ boxShadow: "0 0 0 2px #a6f03c" }, { boxShadow: "0 0 0 0 transparent" }], 1200);
}
const needPro = () => { if (state.pro) return false; goPro(); return true; };

function chip(text, onRemove) {
  const li = document.createElement("li");
  const b = document.createElement("button");
  b.textContent = "✕";
  b.title = "Remove";
  b.onclick = onRemove;
  li.append(text, b);
  return li;
}

function planCard(p) {
  const a = document.createElement("a");
  a.className = "plan" + (p.best ? " best" : "");
  a.href = p.url || FALLBACK_PAY_URL;
  a.target = "_blank";
  a.rel = "noopener";
  const note = p.days === 0 ? "Pay once, yours forever" : p.days > 300 ? `Under ${CURRENCY}${Math.ceil(p.price / 52)} a week` : "Try everything";
  a.innerHTML = `<small></small><b></b><em></em>`;
  a.querySelector("small").textContent = p.name + (p.best ? " · best value" : "");
  a.querySelector("b").textContent = CURRENCY + p.price;
  a.querySelector("em").textContent = note;
  return a;
}

function bestStreak(history) {
  let best = 0, run = 0, prev = null;
  for (const d of Object.keys(history).sort()) {
    if (!(history[d].f > 0)) { run = 0; prev = d; continue; }
    const gap = prev ? (new Date(d) - new Date(prev)) / 86400000 : 1;
    run = gap === 1 && run ? run + 1 : 1;
    best = Math.max(best, run);
    prev = d;
  }
  return best;
}

async function render() {
  state = await getState();
  const pro = state.pro;
  $("plan-pill").textContent = pro ? "PRO" : "FREE";
  $("plan-pill").className = "pill" + (pro ? " on" : "");
  document.querySelectorAll(".pro-only").forEach(e => e.hidden = !pro);
  document.querySelectorAll(".free-only").forEach(e => e.hidden = pro);
  document.querySelectorAll("[data-pro]").forEach(e => e.toggleAttribute("data-locked", !pro));

  // Stats
  const t = dayStats(state.history);
  $("st-today").textContent = fmtMinutes(t.f);
  $("st-streak").textContent = streak(state.history);
  $("st-resisted").textContent = t.r;
  if (pro) {
    const days = [...Array(14)].map((_, i) => dayStats(state.history, 13 - i));
    $("st-week").textContent = fmtMinutes(days.slice(7).reduce((a, d) => a + d.f, 0));
    const max = Math.max(60, ...days.map(d => d.f));
    $("chart").innerHTML = "";
    for (const d of days) {
      const col = document.createElement("div");
      col.title = `${d.day}: ${fmtMinutes(d.f)}`;
      const bar = document.createElement("i");
      bar.style.height = `${(100 * d.f) / max}%`;
      const lab = document.createElement("span");
      lab.textContent = DAY_NAMES[new Date(d.day + "T12:00").getDay()];
      col.append(bar, lab);
      $("chart").append(col);
    }
    $("st-best").textContent = `Best streak: ${bestStreak(state.history)} days`;
  }

  // Filters
  $("f-adult").checked = state.adultFilter;
  $("f-shorts").checked = pro && state.shortsBlock;
  $("f-gambling").checked = pro && state.gamblingFilter;

  // Keywords
  $("kw-count").textContent = pro ? `· ${state.keywords.length}` : `· ${state.keywords.length} of ${FREE_LIMITS.keywords} free`;
  $("kw-list").replaceChildren(...state.keywords.map(k => chip(k, () =>
    guarded(`Stop blocking "${k}"`, async () => set({ keywords: (await getState()).keywords.filter(x => x !== k) })).then(render))));

  // Schedules
  $("sc-days").replaceChildren(...DAY_NAMES.map((n, i) => {
    const b = document.createElement("button");
    b.type = "button";
    b.textContent = n;
    b.title = DAY_LONG[i];
    b.className = pickedDays.includes(i) ? "on" : "";
    b.onclick = () => { pickedDays = pickedDays.includes(i) ? pickedDays.filter(x => x !== i) : [...pickedDays, i].sort(); render(); };
    return b;
  }));
  $("sc-list").replaceChildren(...state.schedules.map((s, idx) => {
    const li = document.createElement("li");
    const days = s.days.length === 7 ? "Every day" : s.days.map(d => DAY_LONG[d]).join(", ");
    const b = document.createElement("button");
    b.textContent = "REMOVE";
    b.onclick = () => guarded("Delete this schedule", async () => {
      const list = (await getState()).schedules.filter((_, i) => i !== idx);
      await set({ schedules: list });
    }).then(render);
    li.append(`${days} · ${toTime(s.start)} to ${toTime(s.end)}${pro ? "" : " (paused, needs Pro)"}`, b);
    return li;
  }));

  // Study mode
  $("allow-mode").checked = pro && state.allowMode;
  $("al-list").replaceChildren(...state.allowlist.map(d => chip(d, async () => {
    await set({ allowlist: (await getState()).allowlist.filter(x => x !== d) });
    render();
  })));

  // Pro / license
  $("free-limits").textContent = `(free: ${FREE_LIMITS.sites} sites, ${FREE_LIMITS.keywords} keywords)`;
  $("pro-active").hidden = !pro;
  $("pro-buy").hidden = pro;
  $("key-remove").hidden = !state.license;
  $("key-input").hidden = $("key-activate").hidden = pro;
  $("key-label").textContent = state.license ? "Your license key" : "Have a license key?";
  if (state.lic) {
    const plan = state.lic.expires ? `valid until ${date(state.lic.expires)}` : "lifetime";
    $("lic-info").textContent = `${state.lic.student ? "Student · " : ""}${plan}${state.lic.email ? ` · licensed to ${state.lic.email}` : ""}`;
    if (!pro) showErr("key-error", `Your Pro key expired on ${date(state.lic.expires)}. Renew below to switch Pro features back on. Your settings are kept.`);
  }
  if (!$("plans").childElementCount) {
    $("plans").append(...PLANS.map(planCard));
    $("student-plans").append(...STUDENT_PLANS.map(planCard));
  }
}

// ---------- Filters ----------
function filterToggle(id, key, label, isPro) {
  $(id).onchange = async (e) => {
    if (isPro && needPro()) { e.target.checked = false; return; }
    if (e.target.checked) await set({ [key]: true });
    else await guarded(`Turn off the ${label}`, () => set({ [key]: false }), { always: true });
    render();
  };
}
filterToggle("f-adult", "adultFilter", "adult content filter", false);
filterToggle("f-shorts", "shortsBlock", "Shorts & Reels blocker", true);
filterToggle("f-gambling", "gamblingFilter", "gambling filter", true);

// ---------- Keywords ----------
$("kw-form").onsubmit = async (e) => {
  e.preventDefault();
  const k = cleanKeyword($("kw-input").value);
  if (k.length < 3) return showErr("kw-error", "Use at least 3 letters, so normal sites don't get caught.");
  if (state.keywords.includes(k)) return showErr("kw-error", "Already on the list.");
  if (!state.pro && state.keywords.length >= FREE_LIMITS.keywords) {
    showErr("kw-error", `The free plan blocks up to ${FREE_LIMITS.keywords} keywords. Pro has no limit.`);
    return goPro();
  }
  showErr("kw-error");
  await set({ keywords: [...state.keywords, k] });
  $("kw-input").value = "";
  render();
};

// ---------- Schedules ----------
$("sc-form").onsubmit = async (e) => {
  e.preventDefault();
  if (needPro()) return;
  const start = toMin($("sc-start").value), end = toMin($("sc-end").value);
  if (!pickedDays.length) return showErr("sc-error", "Pick at least one day.");
  if (start === end) return showErr("sc-error", "Start and end can't be the same time.");
  showErr("sc-error");
  await set({ schedules: [...state.schedules, { days: [...pickedDays], start, end }] });
  render();
};

// ---------- Study mode ----------
$("allow-mode").onchange = async (e) => {
  if (needPro()) { e.target.checked = false; return; }
  if (e.target.checked) {
    if (!state.allowlist.length) alertBox("Add the sites you need below. While study mode is on and blocking is running, everything else is blocked.");
    await set({ allowMode: true });
  } else await guarded("Turn off study mode", () => set({ allowMode: false }));
  render();
};
$("al-form").onsubmit = async (e) => {
  e.preventDefault();
  if (needPro()) return;
  const d = normalizeDomain($("al-input").value);
  if (!d) return showErr("al-error", "That doesn't look like a website. Try something like wikipedia.org");
  showErr("al-error");
  if (state.allowlist.includes(d)) return;
  const add = async () => set({ allowlist: [...(await getState()).allowlist, d] });
  if (state.allowMode) await guarded(`Allow ${d}`, add); else await add();
  $("al-input").value = "";
  render();
};

// ---------- Backup ----------
const BACKUP_KEYS = ["sites", "keywords", "schedules", "allowlist", "alwaysOn", "adultFilter", "gamblingFilter", "shortsBlock", "allowMode"];
$("export").onclick = () => {
  if (needPro()) return;
  const data = { sharpenfocus: 1, exported: new Date().toISOString(), ...Object.fromEntries(BACKUP_KEYS.map(k => [k, state[k]])) };
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([JSON.stringify(data, null, 2)], { type: "application/json" }));
  a.download = `sharpenfocus-backup-${new Date().toISOString().slice(0, 10)}.json`;
  a.click();
};
$("import-label").onclick = (e) => { if (!state.pro) { e.preventDefault(); goPro(); } };
$("import").onchange = async (e) => {
  const file = e.target.files[0];
  e.target.value = "";
  if (!file) return;
  const msg = (m) => { $("backup-msg").textContent = m; $("backup-msg").hidden = false; };
  let data;
  try { data = JSON.parse(await file.text()); } catch { return msg("That file isn't a SharpenFocus backup."); }
  if (!data || data.sharpenfocus !== 1) return msg("That file isn't a SharpenFocus backup.");
  // Importing only ever adds blocking. It never removes sites or turns filters off.
  const s = await getState();
  const union = (a, b, f = (x) => x) => [...new Set([...a, ...(Array.isArray(b) ? b : []).map(f).filter(Boolean)])];
  const scheds = (Array.isArray(data.schedules) ? data.schedules : [])
    .filter(x => Array.isArray(x.days) && Number.isInteger(x.start) && Number.isInteger(x.end))
    .filter(x => !s.schedules.some(y => JSON.stringify(y) === JSON.stringify(x)));
  const next = {
    sites: union(s.sites, data.sites, normalizeDomain),
    keywords: union(s.keywords, data.keywords, cleanKeyword),
    schedules: [...s.schedules, ...scheds],
    alwaysOn: s.alwaysOn || !!data.alwaysOn,
    adultFilter: s.adultFilter || !!data.adultFilter,
    gamblingFilter: s.gamblingFilter || !!data.gamblingFilter,
    shortsBlock: s.shortsBlock || !!data.shortsBlock,
    allowMode: s.allowMode || !!data.allowMode
  };
  const blocked = isBlocking(s) && s.allowMode;
  if (!blocked) next.allowlist = union(s.allowlist, data.allowlist, normalizeDomain);
  await set(next);
  msg(`Imported. ${next.sites.length} sites, ${next.keywords.length} keywords, ${next.schedules.length} schedules.${blocked ? " Allowed sites were skipped because study mode is running." : ""}`);
  render();
};

// ---------- License ----------
$("key-form").onsubmit = async (e) => {
  e.preventDefault();
  const lic = await parseLicense($("key-input").value);
  if (!lic) return showErr("key-error", "That key isn't valid. Copy the whole key from your email, starting with SF1-.");
  if (!isActive(lic)) return showErr("key-error", `That key expired on ${date(lic.expires)}.`);
  showErr("key-error");
  await set({ license: lic.key });
  $("key-input").value = "";
  render();
  alertBox("Pro is on. Welcome aboard. Now go do your best work.");
};
$("key-remove").onclick = () => guarded("Remove your Pro key", async () => {
  await chrome.storage.local.remove("license");
  showErr("key-error");
}).then(render);

chrome.storage.onChanged.addListener(render);
render().then(() => { if (location.hash === "#pro") goPro(); });
