// Celevision: on a touch screen, a video of Home or Subscriptions pulled left goes to Watch later (as in the app).
// The card follows the finger, says what letting go will do, and slides back.
import { $t } from "./i18n.js";
import { state, known, inList, setList } from "./core.js";
import { settings, icon, el, toast } from "./util.js";

const PAGES = new Set(["home", "subs"]);
export const FAR = 0.3;      // of the card's width: past it, letting go saves
export const EDGE = 32;      // px at the screen's right side: the phone's own Back gesture starts there
/** what a finger that moved by [dx], [dy] is doing: "left", "other" (the page's to handle) or "" (too early to say) */
export const direction = (dx, dy) => (Math.hypot(dx, dy) < 10 ? "" : dx < 0 && -dx > Math.abs(dy) * 1.5 ? "left" : "other");

export function initSwipeLater() {
  document.addEventListener("touchstart", (e) => {
    if (!settings.swipeLater || !PAGES.has(state.route) || e.touches.length !== 1 || document.documentElement.classList.contains("tv")) return;
    const c = e.target.closest?.(".vgrid > .card[data-vid]:not(.short)");
    if (!c || c.dataset.swiping) return;
    const x0 = e.touches[0].clientX, y0 = e.touches[0].clientY, w = c.offsetWidth;
    if (x0 > innerWidth - EDGE) return;
    let dir = "", dx = 0, under = null;
    const move = (ev) => {
      if (ev.touches.length !== 1) return end(false);
      const mx = ev.touches[0].clientX - x0;
      if (!dir) dir = direction(mx, ev.touches[0].clientY - y0);
      if (dir === "other") return end(false);
      if (dir !== "left") return;
      if (ev.cancelable) ev.preventDefault();     // the page stays put while the card moves
      if (!under) {
        under = el(`<div class="swipe-later">${icon("later")}<span>${$t("나중에 볼 동영상")}</span></div>`);
        c.dataset.swiping = "1";
        c.append(under);
      }
      dx = Math.max(-w * 0.6, Math.min(0, mx));
      c.style.transform = `translateX(${dx}px)`;
      under.style.width = `${-dx}px`;
      const past = -dx > w * FAR;
      if (past !== under.classList.contains("armed")) { under.classList.toggle("armed", past); navigator.vibrate?.(8); }
    };
    const end = (let_go) => {
      c.removeEventListener("touchmove", move);
      c.removeEventListener("touchend", up);
      c.removeEventListener("touchcancel", cancel);
      if (!under) return;
      if (let_go && -dx > w * FAR) save(c.dataset.vid);
      c.style.transition = "transform .2s ease-out";
      c.style.transform = "translateX(0)";
      const u = under;
      setTimeout(() => { u.remove(); c.style.transition = c.style.transform = ""; delete c.dataset.swiping; }, 220);
    };
    const up = (ev) => { if (under && ev.cancelable) ev.preventDefault(); end(true); };   // no click: the video isn't opened
    const cancel = () => end(false);
    c.addEventListener("touchmove", move, { passive: false });
    c.addEventListener("touchend", up);
    c.addEventListener("touchcancel", cancel);
  }, { passive: true });
}

async function save(id) {
  const v = known.get(id);
  if (!v) return;
  if (inList("wl", id)) return toast($t("Already in Watch later"));
  if (await setList("wl", v, true, true)) toast($t("{0}에 저장됨", $t("나중에 볼 동영상")), $t("실행취소"), () => setList("wl", v, false, true));
}
