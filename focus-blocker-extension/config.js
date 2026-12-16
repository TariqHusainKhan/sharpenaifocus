// Everything you may want to change before publishing lives in this file.

// Voluntary donation link (Support page).
export const DONATE_URL = "https://razorpay.me/@tariqhusainkhan";
export const SUPPORT_EMAIL = "";

// ---------- SharpenFocus Pro ----------
// Prices are in rupees. "url" is the Razorpay Payment Page for that plan.
// Leave a url empty and the button falls back to FALLBACK_PAY_URL.
// "days" is how long a key for that plan lasts (0 = lifetime).
export const CURRENCY = "₹";
export const PLANS = [
  { id: "month", name: "1 Month", price: 49, days: 31, url: "" },
  { id: "year", name: "1 Year", price: 299, days: 366, url: "", best: true },
  { id: "life", name: "Lifetime", price: 599, days: 0, url: "" }
];
// Student prices. The student pays on a separate page and gives their college
// email or ID, which you check before sending the key.
export const STUDENT_PLANS = [
  { id: "year", name: "1 Year · Student", price: 149, days: 366, url: "" },
  { id: "life", name: "Lifetime · Student", price: 299, days: 0, url: "" }
];
export const FALLBACK_PAY_URL = DONATE_URL;

// Free plan limits. Pro has no limits.
export const FREE_LIMITS = { sites: 10, keywords: 3 };

// Public half of the license signing key. Safe to publish: it can only CHECK
// keys, never create them. The private half stays with you (see tools/license).
export const LICENSE_PUBLIC_KEY = {
  kty: "EC",
  crv: "P-256",
  x: "hXi396XOLAUmxCtpBFl6acDP4gLwWaNpUS2KcezGo2c",
  y: "gWHosC-QCgdcYUayvtINpBh1YDWy9l_7k_0YvTd4VKY"
};
