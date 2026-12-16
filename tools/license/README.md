# SharpenFocus Pro: payments and license keys

SharpenFocus Pro is sold through Razorpay. The Chrome Web Store has no payment system any more, so the extension unlocks Pro with a **license key** you send to the buyer after they pay. There is no server and no secret inside the extension.

## How it works

1. The buyer clicks a plan in **Settings & filters → Pro**. It opens your Razorpay Payment Page.
2. They pay. Razorpay emails you (and them) a receipt with their email.
3. You make a key with `issuer.html` and email it to them.
4. They paste the key into the extension. It is checked offline with a public key built into `config.js`.

Keys are signed with an ECDSA P-256 private key. The extension holds only the public half, which can check keys but can't make them. Each key carries the buyer's email (shown as "licensed to …"), the plan and an expiry date, so a shared key is easy to trace.

## One-time setup

### 1. Keep the private key safe
The private key is `license-private-key.json` in the project's `sharpenfocus-licensing/` folder (not in this repo, never commit it). Download it and keep a backup offline, for example on a USB drive and in a password manager. Anyone with this file can make Pro keys.

To make a fresh key pair instead (only needed if the private key ever leaks):
```
node tools/license/issue.mjs --new-keypair license-private-key.json
```
Paste the printed public key into `LICENSE_PUBLIC_KEY` in `focus-blocker-extension/config.js` and publish an update. Old keys stop working, so reissue them to existing buyers.

### 2. Create five Razorpay Payment Pages
In the Razorpay Dashboard: **Payment Pages → + Create Payment Page**. Make one page per plan:

| Page title | Amount (Fixed Amount) | Extra input fields |
| --- | --- | --- |
| SharpenFocus Pro · 1 Month | ₹49 | none |
| SharpenFocus Pro · 1 Year | ₹299 | none |
| SharpenFocus Pro · Lifetime | ₹599 | none |
| SharpenFocus Pro · Student 1 Year | ₹149 | College name, College email or student ID number |
| SharpenFocus Pro · Student Lifetime | ₹299 | College name, College email or student ID number |

For each page:
- Keep the **Email** and **Phone** fields required (you send the key to this email).
- **Page Settings → Action after successful payment → Show custom message**:
  > Thank you! Your SharpenFocus Pro key will arrive by email within 24 hours (usually much sooner). Check your spam folder too.
- Optional: set up **Payment Receipt** so the buyer gets an automatic receipt.
- **Save and Publish**, then copy the page's link.

### 3. Put the links in the extension
Open `focus-blocker-extension/config.js` and paste each link into the `url` of the matching plan in `PLANS` and `STUDENT_PLANS`. Prices and plan lengths are in the same file, so you can change them any time. If a `url` is empty, the button opens your razorpay.me link instead.

## Sending a key (each sale)

1. Razorpay emails you about the payment. Note the buyer's email and which page they used.
2. For a student plan, check the college email or ID looks real (a college domain such as `.ac.in` or `.edu`, or an ID with the college name). If it doesn't, ask for proof or refund the difference.
3. Open `tools/license/issuer.html` in Chrome (double-click it). Choose your `license-private-key.json`, type the buyer's email, pick the plan, tick **Student** if needed, and click **Create key**.
4. Click **Copy email** and send it to the buyer from your email.

Command-line alternative:
```
node tools/license/issue.mjs --key license-private-key.json --email buyer@example.com --plan year [--student]
```

## Later: send keys automatically
When sales grow, you can automate step 3 with a Razorpay webhook (`payment.captured`) pointing at a small serverless function (for example a Cloudflare Worker) that signs a key with the private key, stored as a secret, and emails it. The extension doesn't need to change for this.

## Refunds and lost keys
- Lost key: search your sent mail for the buyer's email and resend it, or make a new one.
- Refunds: refund in Razorpay. Monthly and yearly keys expire by themselves; a refunded lifetime key can't be switched off remotely, which is the trade-off for having no server.
