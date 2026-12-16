# SharpenFocus (Chrome extension, v1.1.0)

Block distracting websites during deep work. Built for students and deep learners.

## Folder guide
- `sharpenfocus-extension.zip`: the package to upload to the Chrome Web Store, or to unzip and load for testing.
- `store/`: everything for the store listing (description, permission answers, privacy policy, screenshots, promo tile, icon).
- `logo/`: logo source (SVG) and a 512px PNG.

## Before you publish
1. Put your payment link in `config.js` (`DONATE_URL`) and rebuild the zip. Until then, the Support page says "Donations open soon".
2. Put your support email into `store/privacy-policy.html` (replace `YOUR_SUPPORT_EMAIL`).

## Test locally
1. Unzip the zip into a folder, open `chrome://extensions`, turn on Developer mode, click **Load unpacked**.
2. A welcome page opens. Pin the extension and create your lock.

## Features
- Deep work sessions of 1, 2, 3 hours or custom.
- Nuclear mode: no ending early and no removing sites until time is up.
- Password lock plus a hand-typed quote to end early or unblock.
- One-click "Block this site", always-on blocking, daily "pulled back" counter.
- Blocked page: FOCUS texture, I AM INDISTRACTABLE frame, affirmations, sourced quotes, type the phrase 10 times to recommit.
- Welcome page on install, donate page with any amount.
- Everything is stored locally. No servers, tracking or ads.

### New in v1.1
Free:
- Adult content filter with forced SafeSearch (Google, Bing, DuckDuckGo).
- Keyword blocking (up to 3), up to 10 blocked sites.
- Focus stats: deep work minutes today, day streak, pulled-back count.
- Settings & filters page (`options.html`).

Pro (license key, sold on Razorpay):
- Unlimited sites and keywords.
- Focus schedules (days + times, overnight supported).
- Study mode: allowlist only, everything else blocked while blocking is on.
- Shorts & Reels blocker (YouTube, Instagram, Facebook), gambling filter.
- 14-day chart, weekly total, best streak.
- Backup and restore (import only ever adds blocking).

Prices, plan lengths, payment links and free limits are all in `config.js`.
How to set up Razorpay and send keys: [`tools/license/README.md`](../tools/license/README.md).

Note: `sharpenfocus-extension.zip` is still the v1.0.0 package under store review. Build the v1.1 zip from this folder (leave out `store/`, `logo/` and the old zip).
