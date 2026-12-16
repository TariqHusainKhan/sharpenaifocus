import { getState, bumpDay, isBlocking } from "./shared.js";
import { buildRules, checkUrl, blockPageUrl } from "./rules.js";

async function applyRules() {
  const state = await getState();
  const existing = await chrome.declarativeNetRequest.getDynamicRules();
  const rules = buildRules(state);
  const sig = (list) => JSON.stringify(list.map(r => [r.id, r.priority, r.action, r.condition]).sort((a, b) => a[0] - b[0]));
  if (sig(existing) !== sig(rules)) {
    await chrome.declarativeNetRequest.updateDynamicRules({ removeRuleIds: existing.map(r => r.id), addRules: rules });
  }
  await redirectOpenTabs(state);
  await updateBadge(state);
}

// Tabs already open on something that is now blocked get sent to the block page too.
async function redirectOpenTabs(state) {
  const tabs = await chrome.tabs.query({});
  for (const tab of tabs) {
    const hit = tab.url && checkUrl(tab.url, state);
    if (hit) chrome.tabs.update(tab.id, { url: blockPageUrl(hit) });
  }
}

async function updateBadge(state) {
  await chrome.action.setBadgeText({ text: isBlocking(state) ? "ON" : "" });
  await chrome.action.setBadgeBackgroundColor({ color: "#2f6f4f" });
}

// Sites like YouTube change page without a new request, so watch address changes as well.
chrome.tabs.onUpdated.addListener(async (tabId, info) => {
  if (!info.url) return;
  const hit = checkUrl(info.url, await getState());
  if (hit) chrome.tabs.update(tabId, { url: blockPageUrl(hit) });
});

// Focus minutes are counted when a session ends, early or on time.
function recordSession(old) {
  if (!old || !old.endsAt) return;
  const started = old.endsAt - (old.minutes || 0) * 60000;
  const mins = Math.round((Math.min(Date.now(), old.endsAt) - started) / 60000);
  if (mins > 0) bumpDay("f", mins);
}

chrome.storage.onChanged.addListener((changes, area) => {
  if (area !== "local") return;
  if (changes.session) {
    const s = changes.session.newValue;
    chrome.alarms.clear("session-end");
    if (s && s.endsAt > Date.now()) chrome.alarms.create("session-end", { when: s.endsAt });
    if (!s) recordSession(changes.session.oldValue);
  }
  if (changes.history && Object.keys(changes).length === 1) return;
  applyRules();
});

chrome.alarms.onAlarm.addListener(async (alarm) => {
  if (alarm.name === "session-end") await chrome.storage.local.set({ session: null });
  // Each minute: start or stop scheduled blocking, and expire licenses.
  if (alarm.name === "tick") {
    const { session } = await chrome.storage.local.get("session");
    if (session && session.endsAt <= Date.now()) await chrome.storage.local.set({ session: null });
    else applyRules();
  }
});

chrome.runtime.onInstalled.addListener((details) => {
  chrome.alarms.create("tick", { periodInMinutes: 1 });
  applyRules();
  if (details.reason === "install") chrome.tabs.create({ url: chrome.runtime.getURL("welcome.html") });
});
chrome.runtime.onStartup.addListener(() => {
  chrome.alarms.create("tick", { periodInMinutes: 1 });
  applyRules();
});
