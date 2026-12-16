import { getState, normalizeDomain, isBlocking, isNuclear, createAccount, checkLogin, randomQuote, sameText, dayStats, streak, fmtMinutes } from "./shared.js";
import { FREE_LIMITS } from "./config.js";

const $ = (id) => document.getElementById(id);
let timer = null;
let pendingMinutes = 0;
let pendingUnlock = null; // { reason, action }
let challenge = null;

const fmt = (ms) => {
  const t = Math.max(0, Math.floor(ms / 1000));
  return [Math.floor(t / 3600), Math.floor(t / 60) % 60, t % 60].map(n => String(n).padStart(2, "0")).join(":");
};
const hoursText = (min) => min % 60 === 0 ? `${min / 60} hour${min === 60 ? "" : "s"}` : `${min} minutes`;

async function render() {
  const state = await getState();
  const nuclear = isNuclear(state);

  $("status").textContent = nuclear ? "NUCLEAR" : isBlocking(state) ? "BLOCKING" : "OFF";
  $("status").className = "pill" + (isBlocking(state) ? " on" : "") + (nuclear ? " nuke" : "");

  const showUnlock = !!pendingUnlock;
  $("setup").hidden = !!state.account || showUnlock;
  $("main").hidden = !state.account || showUnlock;
  $("unlock").hidden = !showUnlock;
  if (!state.account || showUnlock) return;

  const confirming = pendingMinutes > 0 && !state.session;
  $("idle").hidden = !!state.session || confirming;
  $("nuclear-confirm").hidden = !confirming;
  $("running").hidden = !state.session;
  $("stop").hidden = nuclear;
  $("nuclear-note").hidden = !nuclear;
  $("running-label").textContent = nuclear ? "Nuclear deep work" : "In deep work";
  $("count").textContent = state.sites.length ? `(${state.sites.length})` : "";
  const d = dayStats(state.history), st = streak(state.history);
  $("today").textContent = [st ? `🔥 ${st}-day streak` : "", d.f ? `${fmtMinutes(d.f)} today` : "", d.r ? `${d.r}× pulled back` : ""].filter(Boolean).join(" · ");
  $("go-pro").textContent = state.pro ? "PRO" : "⚡ Go Pro";
  $("go-pro").className = "donate" + (state.pro ? " is-pro" : "");
  renderBlockCurrent(state);

  clearInterval(timer);
  if (state.session) {
    const tick = () => {
      const left = state.session.endsAt - Date.now();
      $("countdown").textContent = fmt(left);
      const total = (state.session.minutes || 60) * 60000;
      $("bar-fill").style.width = `${Math.min(100, 100 * (1 - left / total))}%`;
      if (left <= 0) { clearInterval(timer); render(); }
    };
    tick();
    timer = setInterval(tick, 1000);
  }

  const list = $("site-list");
  list.innerHTML = "";
  if (!state.sites.length) {
    const li = document.createElement("li");
    li.className = "empty";
    li.textContent = "No sites yet. Add one above.";
    list.appendChild(li);
  }
  for (const site of state.sites) {
    const li = document.createElement("li");
    const name = document.createElement("span");
    name.textContent = site;
    const rm = document.createElement("button");
    rm.textContent = "REMOVE";
    rm.disabled = nuclear;
    rm.onclick = () => guarded(`Unblock ${site}`, async () => {
      const s = await getState();
      await chrome.storage.local.set({ sites: s.sites.filter(x => x !== site) });
    });
    li.append(name, rm);
    list.appendChild(li);
  }

  $("always-on").checked = state.alwaysOn;
  $("always-on").disabled = nuclear && state.alwaysOn;
}

// One-click "Block <current site>" using the active tab's address.
async function renderBlockCurrent(state) {
  const btn = $("block-current");
  const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
  const domain = tab && tab.url && /^https?:/.test(tab.url) ? normalizeDomain(tab.url) : null;
  btn.hidden = !domain || state.sites.includes(domain);
  if (btn.hidden) return;
  btn.textContent = `+ Block ${domain}`;
  btn.onclick = async () => {
    const s = await getState();
    if (!(await canAddSite(s))) return;
    if (!s.sites.includes(domain)) await chrome.storage.local.set({ sites: [...s.sites, domain] });
    render();
  };
}

// Free plan: up to FREE_LIMITS.sites sites. Sites added before the limit existed are kept.
async function canAddSite(s) {
  if (s.pro || s.sites.length < FREE_LIMITS.sites) return true;
  $("error").hidden = false;
  $("error").innerHTML = "";
  const a = document.createElement("a");
  a.href = "options.html#pro"; a.target = "_blank"; a.textContent = "Go Pro for unlimited sites.";
  $("error").append(`The free plan blocks up to ${FREE_LIMITS.sites} sites. `, a);
  return false;
}

// Run an action straight away if nothing is being blocked, otherwise make the user earn it.
async function guarded(reason, action) {
  const state = await getState();
  if (isNuclear(state)) return;
  if (!isBlocking(state)) { await action(); return render(); }
  pendingUnlock = { reason, action };
  challenge = randomQuote(90);
  $("unlock-reason").textContent = `${reason}?`;
  $("unlock-quote").textContent = `"${challenge.text}" (${challenge.author})`;
  $("unlock-form").reset();
  $("unlock-error").hidden = true;
  render();
}

function closeUnlock() { pendingUnlock = null; challenge = null; render(); }

async function startSession(minutes) {
  if (!(minutes > 0)) return;
  if ($("nuclear").checked) {
    pendingMinutes = minutes;
    $("nc-duration").textContent = hoursText(minutes);
    return render();
  }
  await chrome.storage.local.set({ session: { endsAt: Date.now() + minutes * 60000, mode: "normal", minutes } });
  render();
}

document.querySelectorAll(".durations button").forEach(b => b.onclick = () => startSession(Number(b.dataset.min)));
$("start-custom").onclick = () => startSession(Number($("custom-min").value));
$("nc-cancel").onclick = () => { pendingMinutes = 0; render(); };
$("nc-go").onclick = async () => {
  await chrome.storage.local.set({ session: { endsAt: Date.now() + pendingMinutes * 60000, mode: "nuclear", minutes: pendingMinutes } });
  pendingMinutes = 0;
  $("nuclear").checked = false;
  render();
};

$("stop").onclick = () => guarded("End this session early", async () => {
  await chrome.storage.local.set({ session: null });
});

$("add-form").onsubmit = async (e) => {
  e.preventDefault();
  const domain = normalizeDomain($("site-input").value);
  $("error").hidden = !!domain;
  if (!domain) { $("error").textContent = "That doesn't look like a website. Try something like youtube.com"; return; }
  const s = await getState();
  if (!(await canAddSite(s))) return;
  if (!s.sites.includes(domain)) await chrome.storage.local.set({ sites: [...s.sites, domain] });
  $("site-input").value = "";
  render();
};

$("always-on").onchange = async (e) => {
  if (e.target.checked) { await chrome.storage.local.set({ alwaysOn: true }); return render(); }
  e.target.checked = true; // stays on unless the unlock succeeds
  guarded("Turn off always-on blocking", async () => { await chrome.storage.local.set({ alwaysOn: false }); });
};

$("setup-form").onsubmit = async (e) => {
  e.preventDefault();
  const u = $("setup-user").value.trim(), p = $("setup-pass").value, p2 = $("setup-pass2").value;
  const err = !u ? "Pick a username." : p.length < 8 ? "Use at least 8 characters." : p !== p2 ? "The passwords don't match." : "";
  $("setup-error").hidden = !err;
  $("setup-error").textContent = err;
  if (err) return;
  await createAccount(u, p);
  render();
};

$("unlock-typed").addEventListener("paste", e => e.preventDefault());
$("unlock-typed").addEventListener("drop", e => e.preventDefault());
$("unlock-cancel").onclick = closeUnlock;
$("unlock-form").onsubmit = async (e) => {
  e.preventDefault();
  const state = await getState();
  const showErr = (m) => { $("unlock-error").textContent = m; $("unlock-error").hidden = false; };
  if (!(await checkLogin(state.account, $("unlock-user").value, $("unlock-pass").value))) return showErr("Wrong username or password.");
  if (!sameText($("unlock-typed").value, challenge.text)) return showErr("The quote doesn't match yet. Type every word.");
  if (isNuclear(state)) return closeUnlock();
  await pendingUnlock.action();
  closeUnlock();
};

render();
