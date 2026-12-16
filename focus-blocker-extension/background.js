import { getState, isBlocking } from "./shared.js";

const BLOCK_PAGE = "/blocked.html";

async function applyRules() {
  const state = await getState();
  const existing = await chrome.declarativeNetRequest.getDynamicRules();
  const addRules = isBlocking(state)
    ? state.sites.map((domain, i) => ({
        id: i + 1,
        priority: 1,
        action: { type: "redirect", redirect: { extensionPath: BLOCK_PAGE + "?site=" + encodeURIComponent(domain) } },
        condition: { requestDomains: [domain], resourceTypes: ["main_frame", "sub_frame"] }
      }))
    : [];
  await chrome.declarativeNetRequest.updateDynamicRules({
    removeRuleIds: existing.map(r => r.id),
    addRules
  });
  if (isBlocking(state)) await redirectOpenTabs(state.sites);
  await updateBadge(state);
}

// Tabs that were already open on a blocked site get sent to the block page too.
async function redirectOpenTabs(sites) {
  const tabs = await chrome.tabs.query({});
  for (const tab of tabs) {
    if (!tab.url || !/^https?:/.test(tab.url)) continue;
    const host = new URL(tab.url).hostname.replace(/^www\./, "");
    const match = sites.find(d => host === d || host.endsWith("." + d));
    if (match) chrome.tabs.update(tab.id, { url: chrome.runtime.getURL(BLOCK_PAGE + "?site=" + encodeURIComponent(match)) });
  }
}

async function updateBadge(state) {
  const on = isBlocking(state);
  await chrome.action.setBadgeText({ text: on ? "ON" : "" });
  await chrome.action.setBadgeBackgroundColor({ color: "#2f6f4f" });
}

chrome.storage.onChanged.addListener((changes, area) => {
  if (area !== "local") return;
  if (changes.session) {
    const s = changes.session.newValue;
    chrome.alarms.clear("session-end");
    if (s && s.endsAt > Date.now()) chrome.alarms.create("session-end", { when: s.endsAt });
  }
  applyRules();
});

chrome.alarms.onAlarm.addListener(async (alarm) => {
  if (alarm.name === "session-end") {
    await chrome.storage.local.set({ session: null });
  }
});

chrome.runtime.onInstalled.addListener((details) => {
  applyRules();
  if (details.reason === "install") chrome.tabs.create({ url: chrome.runtime.getURL("welcome.html") });
});
chrome.runtime.onStartup.addListener(applyRules);
