// Lock challenge for full pages: password plus a hand-typed quote before anything
// that loosens blocking. Same rules as the popup.
import { getState, isBlocking, isNuclear, checkLogin, randomQuote, sameText } from "./shared.js";

function el(tag, props = {}, ...kids) {
  const e = Object.assign(document.createElement(tag), props);
  e.append(...kids);
  return e;
}

function ask(reason, account) {
  return new Promise((resolve) => {
    const q = randomQuote(90);
    const user = el("input", { placeholder: "Username", autocomplete: "off" });
    const pass = el("input", { type: "password", placeholder: "Password", autocomplete: "off" });
    const typed = el("textarea", { rows: 4, placeholder: "Type the quote here" });
    typed.addEventListener("paste", e => e.preventDefault());
    typed.addEventListener("drop", e => e.preventDefault());
    const err = el("p", { className: "error", hidden: true });
    const stay = el("button", { type: "button", className: "btn", textContent: "Stay focused" });
    const go = el("button", { type: "submit", className: "btn ghost", textContent: "Unlock" });
    const form = el("form", { className: "modal card stack" },
      el("p", { className: "eyebrow", textContent: "Unlock" }),
      el("h3", { textContent: `${reason}?` }),
      el("p", { className: "note", textContent: "Take a breath. If this is really needed, prove it." }),
      user, pass,
      el("p", { className: "note", textContent: "Then type this out exactly. No pasting." }),
      el("blockquote", { textContent: `"${q.text}" (${q.author})` }),
      typed, err, el("div", { className: "row" }, stay, go));
    const shade = el("div", { className: "shade" }, form);
    const close = (ok) => { shade.remove(); resolve(ok); };
    stay.onclick = () => close(false);
    form.onsubmit = async (e) => {
      e.preventDefault();
      const fail = (m) => { err.textContent = m; err.hidden = false; };
      if (!(await checkLogin(account, user.value, pass.value))) return fail("Wrong username or password.");
      if (!sameText(typed.value, q.text)) return fail("The quote doesn't match yet. Type every word.");
      close(true);
    };
    document.body.append(shade);
    user.focus();
  });
}

// Runs action right away when nothing is blocking (or always for an "always" filter
// when there's no lock), refuses in nuclear mode, otherwise asks for the lock.
export async function guarded(reason, action, { always = false } = {}) {
  const state = await getState();
  if (isNuclear(state)) { alertBox("Nuclear mode is on. This can wait until the session ends."); return false; }
  const needLock = state.account && (always || isBlocking(state));
  if (needLock && !(await ask(reason, state.account))) return false;
  await action();
  return true;
}

export function alertBox(text) {
  const ok = el("button", { className: "btn", textContent: "OK" });
  const shade = el("div", { className: "shade" }, el("div", { className: "modal card stack" }, el("p", { textContent: text }), ok));
  ok.onclick = () => shade.remove();
  document.body.append(shade);
}
