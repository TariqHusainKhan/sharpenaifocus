// Turns the saved settings into declarativeNetRequest rules, plus a matching
// URL check for pages that change address without a new request (YouTube, Instagram).
import { isBlocking } from "./shared.js";

export const ADULT_DOMAINS = [
  "pornhub.com", "xvideos.com", "xnxx.com", "xhamster.com", "redtube.com", "youporn.com", "tube8.com",
  "spankbang.com", "eporner.com", "txxx.com", "hqporner.com", "porn.com", "beeg.com", "tnaflix.com",
  "youjizz.com", "motherless.com", "4tube.com", "porntrex.com", "thumbzilla.com", "drtuber.com",
  "brazzers.com", "onlyfans.com", "fansly.com", "chaturbate.com", "stripchat.com", "bongacams.com",
  "livejasmin.com", "cam4.com", "myfreecams.com", "camsoda.com", "rule34.xxx", "e-hentai.org",
  "nhentai.net", "hanime.tv", "hentaihaven.xxx", "literotica.com", "xxx"
];
// Words that, anywhere in a web address, mean adult content. Kept narrow to avoid
// blocking normal sites (e.g. "sex" would hit "essex").
export const ADULT_WORDS = ["porn", "xxx", "hentai", "xvideo", "xnxx", "nsfw", "onlyfans", "camgirl", "nudes"];
export const GAMBLING_DOMAINS = [
  "bet365.com", "1xbet.com", "betway.com", "dream11.com", "my11circle.com", "mpl.live", "parimatch.com",
  "stake.com", "dafabet.com", "fun88.com", "10cric.com", "pokerstars.com", "adda52.com", "rummycircle.com",
  "junglee.com", "winzo.games", "betfair.com", "williamhill.com", "draftkings.com", "fanduel.com",
  "pokerbaazi.com", "4rabet.com", "melbet.com", "mostbet.com", "batery.in", "rajabets.com"
];
export const SHORTS_PATHS = ["youtube.com/shorts", "instagram.com/reels", "instagram.com/reel/", "facebook.com/reel", "facebook.com/reels"];
const SAFE_SEARCH = [
  { domains: ["google.com", "google.co.in", "google.co.uk", "google.ca", "google.com.au", "google.ae", "google.com.pk", "google.com.bd", "google.lk", "google.com.np"], path: "/search", key: "safe", value: "active" },
  { domains: ["bing.com"], path: "/search", key: "adlt", value: "strict" },
  { domains: ["duckduckgo.com"], path: "/", key: "kp", value: "1" }
];

export const cleanKeyword = (k) => (k || "").toLowerCase().replace(/[*|^\s]+/g, " ").trim();

const page = (reason, site) => "/blocked.html?r=" + reason + "&site=" + encodeURIComponent(site);
const redirect = (reason, site) => ({ type: "redirect", redirect: { extensionPath: page(reason, site) } });
const FRAMES = ["main_frame", "sub_frame"];

export function buildRules(state) {
  const rules = [];
  const add = (id, priority, action, condition) => rules.push({ id, priority, action, condition });
  const blocking = isBlocking(state);

  if (blocking) {
    state.sites.forEach((d, i) => add(1 + i, 1, redirect("site", d), { requestDomains: [d], resourceTypes: FRAMES }));
    state.keywords.map(cleanKeyword).filter(Boolean).forEach((k, i) =>
      add(10000 + i, 3, redirect("keyword", k), { urlFilter: k, resourceTypes: ["main_frame"] }));
  }
  if (state.adultFilter) {
    add(20000, 5, redirect("adult", "adult content"), { requestDomains: ADULT_DOMAINS, resourceTypes: FRAMES });
    ADULT_WORDS.forEach((w, i) => add(20001 + i, 5, redirect("adult", "adult content"), { urlFilter: w, resourceTypes: ["main_frame"] }));
    SAFE_SEARCH.forEach((s, i) => add(20100 + i, 4,
      { type: "redirect", redirect: { transform: { queryTransform: { addOrReplaceParams: [{ key: s.key, value: s.value }] } } } },
      { requestDomains: s.domains, urlFilter: "|https://*" + s.path + "?", resourceTypes: ["main_frame"] }));
  }
  if (state.pro && state.gamblingFilter)
    add(21000, 5, redirect("gambling", "gambling"), { requestDomains: GAMBLING_DOMAINS, resourceTypes: FRAMES });
  if (state.pro && state.shortsBlock)
    SHORTS_PATHS.forEach((p, i) => add(22000 + i, 5, redirect("shorts", p.split("/")[0]), { urlFilter: "||" + p, resourceTypes: ["main_frame"] }));
  if (state.pro && state.allowMode && blocking) {
    // Study mode: every page is blocked except the allowlist.
    add(23000, 1, redirect("allow", "study mode"), { urlFilter: "|http", resourceTypes: ["main_frame"] });
    if (state.allowlist.length) add(23001, 2, { type: "allow" }, { requestDomains: state.allowlist, resourceTypes: ["main_frame"] });
  }
  return rules;
}

const onDomain = (host, list) => list.find(d => host === d || host.endsWith("." + d));

// Same decisions as buildRules, for one URL. Returns { r: reason, site } or null.
export function checkUrl(url, state) {
  let u;
  try { u = new URL(url); } catch { return null; }
  if (!/^https?:$/.test(u.protocol)) return null;
  const host = u.hostname.replace(/^www\./, "");
  const low = url.toLowerCase();
  const path = host + u.pathname.toLowerCase();
  const blocking = isBlocking(state);
  if (state.adultFilter && (onDomain(host, ADULT_DOMAINS) || ADULT_WORDS.some(w => low.includes(w)))) return { r: "adult", site: "adult content" };
  if (state.pro && state.gamblingFilter && onDomain(host, GAMBLING_DOMAINS)) return { r: "gambling", site: "gambling" };
  if (state.pro && state.shortsBlock) {
    const p = SHORTS_PATHS.find(p => path.startsWith(p) || path.replace(/^m\./, "").startsWith(p));
    if (p) return { r: "shorts", site: p.split("/")[0] };
  }
  if (!blocking) return null;
  const k = state.keywords.map(cleanKeyword).filter(Boolean).find(k => low.includes(k));
  if (k) return { r: "keyword", site: k };
  if (state.pro && state.allowMode) return onDomain(host, state.allowlist) ? null : { r: "allow", site: "study mode" };
  const d = onDomain(host, state.sites);
  if (d) return { r: "site", site: d };
  return null;
}

export const blockPageUrl = (hit) => chrome.runtime.getURL(page(hit.r, hit.site));
