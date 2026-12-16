import { DONATE_URL } from "./config.js";
const pay = document.getElementById("pay");
if (DONATE_URL) pay.href = DONATE_URL;
else { pay.hidden = true; document.getElementById("soon").hidden = false; }
