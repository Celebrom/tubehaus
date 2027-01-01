// Celevision: the speeds kept with the account: plSpeed (a playlist's) and chSpeed (a channel's), {"<id>": 1.5}. The
// account's own list is read first: the app or another tab may have changed another entry since this page opened (unless
// this browser has one still to send).
import { settings, local, api } from "./util.js";
import { withListRate } from "./speed.js";

let turn = Promise.resolve();
/** [id]'s speed in settings[name], 0 = none; one after the other, so two in a row are both kept */
export const keepRate = (name, id, r) => (turn = turn.then(async () => {
  let now = settings[name];
  const who = local.get("settingsFor", "");
  if (who && !local.get("settingsDirty", []).includes(name)) {
    try { const a = await api("/api/p/yt/settings", { quiet: true }); if (a?.settings && who === "u:" + (a.user || "")) now = a.settings[name] || {}; } catch { }
  }
  const next = withListRate(now, id, r);
  if (JSON.stringify(next) !== JSON.stringify(settings[name])) settings[name] = next;
}));
