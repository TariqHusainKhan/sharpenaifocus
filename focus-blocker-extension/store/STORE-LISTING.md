# SharpenFocus: Chrome Web Store submission kit

Copy each section into the matching field of the Chrome Web Store Developer Dashboard.

## Store listing

**Name:** SharpenFocus

**Summary** (max 132 characters):
Block distracting sites during deep work. Timed sessions, nuclear mode and a password lock to keep you on task.

**Category:** Productivity → Tools (or "Workflow & Planning")

**Language:** English

**Description:**

SharpenFocus blocks the websites that steal your study and work time, and makes it hard to give in when the urge hits. It's built for students, learners and anyone who wants real deep work.

DEEP WORK IN ONE CLICK
• Start a 1, 2 or 3 hour session, or set your own length.
• Blocked sites stay blocked until the timer ends.
• Block the site you're on with one click, or type any address. Subdomains are covered too.

NUCLEAR MODE
• For when you really mean it. Once started, you can't end the session or remove sites until time is up. Not even with your password.

HARD TO QUIT ON YOURSELF
• Set a private username and password.
• Ending a session early or unblocking a site needs both, plus typing out a motivational quote by hand. Pasting is blocked.

A BLOCKED PAGE THAT PULLS YOU BACK
• Instead of the distraction, you see "I AM INDISTRACTABLE", your deep work affirmation and a countdown.
• Real quotes from people like Nelson Mandela, Malcolm X, Michael Jordan, David Goggins and A. P. J. Abdul Kalam.
• Type "I AM INDISTRACTABLE" ten times to recommit and get back to work. It never opens the blocked site.
• See how many times you pulled yourself back today.

PRIVATE BY DESIGN
• No accounts, no ads, no tracking.
• Your block list and lock stay on your computer. Nothing is sent anywhere.

FREE
SharpenFocus is free. If it helps you, you can support development with a voluntary donation of any amount. Donations don't unlock features.

Tip: turn on "Allow in Incognito" in the extension's details so private windows are covered too.

## Graphics (in the store/ folder)
- Store icon: `store-icon-128.png`
- Screenshots (1280×800): `screenshots/1-blocked-page.png` to `5-welcome.png`
- Small promo tile (440×280): `promo-tile-440x280.png`

## Privacy practices tab

**Single purpose:**
SharpenFocus blocks websites the user chooses during timed focus sessions (or at all times), to help them avoid distractions while studying or working.

**Permission justifications:**
- `storage`: Saves the user's block list, session timer, password hash and daily counter locally on the device.
- `declarativeNetRequest`: Redirects requests to sites on the user's block list to the extension's "back to work" page while blocking is on.
- `alarms`: Ends a focus session at the time the user chose, even if the popup is closed.
- Host permission (`<all_urls>`): The user can block any website they choose, so the extension needs access to redirect those sites. It is also used to read the current tab's address for the one-click "Block this site" button, and to send already-open tabs of a blocked site to the block page when a session starts. Page content is never read or changed.

**Remote code:** No, I am not using remote code. All code is packaged in the extension.

**Data usage** (tick these):
- Authentication information: Yes. A username and salted password hash, stored locally only, used to unlock the user's own sessions.
- Website content / web history: No. Addresses are compared to the block list in the moment and not stored.
- All others: No.

Certify all three statements: not sold to third parties, not used for unrelated purposes, not used for creditworthiness or lending.

**Privacy policy URL:** host `privacy-policy.html` (see steps) and paste its public link.

## Distribution
- Visibility: Public
- Regions: All regions
- Pricing: Free (the donate button links to an external payment page)

---

# v1.1 update (submit after v1.0 is approved)

**Summary** (max 132 characters):
Block distracting sites, adult content and Shorts. Deep work sessions, schedules, study mode, streaks and a password lock.

**Add to the description, after "A BLOCKED PAGE THAT PULLS YOU BACK":**

FILTERS
• Adult content filter with forced SafeSearch on Google, Bing and DuckDuckGo. Free for everyone.
• Block any web address that contains a keyword, like "memes" or "trailer".

TRACK YOUR FOCUS
• Deep work minutes, a daily streak and how often you pulled yourself back.

SHARPENFOCUS PRO (optional, from ₹49)
• Unlimited sites and keywords (free: 10 sites, 3 keywords).
• Focus schedules that switch blocking on by themselves.
• Study mode: allow only the sites you need, block everything else.
• Shorts & Reels blocker and a gambling and betting filter.
• 14-day focus chart, weekly total, best streak.
• Backup and restore your setup.
• Student prices from ₹149 a year.
Pro is bought on an external Razorpay page and unlocked with a license key. Everything else stays free.

**Replace the "FREE" paragraph with:**
FREE AT ITS CORE
Sessions, nuclear mode, the lock, the blocked page and the adult filter are free forever. Pro adds power features for a small price, with a student discount.

**Privacy practices tab changes:**
- `storage` justification: add "filters, keywords, schedules, focus history and an optional license key".
- Data usage: still only "Authentication information". The license key is checked on the device and never sent.

**Distribution → Pricing:** keep "Free". In "Contains in-app purchases" (if shown), answer Yes: Pro is sold on an external payment page.
