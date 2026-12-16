import { getState, randomQuote, today } from "./shared.js";

const $ = (id) => document.getElementById(id);
const quote = randomQuote();
const site = new URLSearchParams(location.search).get("site");

$("site").textContent = site ? `${site} / blocked` : "Blocked";

// Fill the page with FOCUS FOCUS, enough to cover any window size.
function fillTexture() {
  const count = Math.ceil((innerWidth * innerHeight) / 4000) + 150;
  const el = $("texture");
  el.innerHTML = "";
  const frag = document.createDocumentFragment();
  for (let i = 0; i < count; i++) { const s = document.createElement("span"); s.textContent = "FOCUS "; frag.appendChild(s); }
  el.appendChild(frag);
}
fillTexture();
addEventListener("resize", fillTexture);
$("quote").textContent = `“${quote.text}”`;
$("author").textContent = quote.author;
$("source").textContent = quote.source || "";

// Recommit by typing the phrase 10 times. Case, spacing and punctuation don't matter.
const PHRASE = "i am indistractable";
const NEEDED = 10;
const countPhrase = (v) => (v.toLowerCase().replace(/[^a-z]+/g, " ").match(/i am indistractable/g) || []).length;
const done = () => countPhrase($("typed").value) >= NEEDED;

$("typed").addEventListener("paste", e => e.preventDefault());
$("typed").addEventListener("drop", e => e.preventDefault());
$("typed").addEventListener("input", () => {
  $("progress").textContent = `${Math.min(countPhrase($("typed").value), NEEDED)} / ${NEEDED}`;
  $("go").disabled = !done();
});
$("progress").textContent = `0 / ${NEEDED}`;

// Recommitting never opens the blocked site. It records the win and sends the tab to a fresh new tab page.
$("recommit").onsubmit = async (e) => {
  e.preventDefault();
  if (!done()) return;
  const s = await getState();
  const stats = s.stats.day === today() ? s.stats : { day: today(), resisted: 0 };
  await chrome.storage.local.set({ stats: { day: stats.day, resisted: stats.resisted + 1 } });
  const tab = await chrome.tabs.getCurrent();
  chrome.tabs.update(tab.id, { url: "chrome://newtab" });
};

const fmt = (ms) => {
  const t = Math.max(0, Math.floor(ms / 1000));
  const h = Math.floor(t / 3600), m = Math.floor(t / 60) % 60, sec = t % 60;
  return (h ? `${h}:${String(m).padStart(2, "0")}` : `${m}`) + `:${String(sec).padStart(2, "0")}`;
};

async function tick() {
  const s = await getState();
  const el = $("remaining");
  if (s.session) el.textContent = `${fmt(s.session.endsAt - Date.now())} left in your ${s.session.mode === "nuclear" ? "nuclear " : ""}deep work session`;
  else if (s.alwaysOn) el.textContent = "This site is on your always-blocked list.";
  else el.textContent = "Your session is over. Well done.";
  const n = s.stats.day === today() ? s.stats.resisted : 0;
  $("resisted").textContent = n ? `You've pulled yourself back ${n} time${n === 1 ? "" : "s"} today.` : "";
}
tick();
setInterval(tick, 1000);
