// Celevision: the site's settings follow the account. The server keeps them (/yt/settings, plus/server-patch.py); this
// browser keeps its copy in localStorage as before, so a page still draws at once and works when the server doesn't answer.
// What belongs to one screen, its speakers or its connection stays in the browser, and a TV (its layout sets some of
// these by itself) neither sends nor takes any.
export const DEVICE = new Set(["lang", "quality", "fpsPref", "dataSaver", "fitScreen", "streamServer", "buffer", "nativeIphone",
  "volume", "musicVolume", "muted", "theater", "soundNorm", "soundVideo", "fx"]);
const same = (a, b) => JSON.stringify(a) === JSON.stringify(b);

/**
 * What to do with the server's answer: {apply: settings to change here, send: settings the server should get}.
 * [mine] this browser's settings, [defaults] the site's, [theirs] the account's on the server, [dirty] the names changed
 * here that the server hasn't got yet, [known]: whose settings this browser has ("" nobody's yet), [user] who this is.
 */
export function plan({ mine, defaults, theirs, dirty, known, user }) {
  const apply = {}, send = {}, first = known === "", other = !first && known !== user;
  for (const k of Object.keys(defaults)) {
    if (DEVICE.has(k)) continue;
    if (other) {                                     // someone else's were here: theirs don't stay for this person
      const v = k in theirs ? theirs[k] : defaults[k];
      if (!same(mine[k], v)) apply[k] = v;
    } else if (!first && dirty.includes(k)) send[k] = mine[k];        // changed here last
    else if (k in theirs) { if (!same(mine[k], theirs[k])) apply[k] = theirs[k]; }
    else if (first && !same(mine[k], defaults[k])) send[k] = mine[k]; // chosen here before the account kept any
  }
  return { apply, send };
}

/** [io]: settings, defaults, local (get/set), api, applied(names, first) */
export async function startAccountSettings({ settings, defaults, local, api, applied, wait = 500 }) {
  let quiet = false, ready = false, timer = 0;
  const dirty = new Set(local.get("settingsDirty", []));
  const note = () => local.set("settingsDirty", [...dirty]);
  const push = async (vals) => {
    const names = Object.keys(vals);
    if (!names.length) return;
    try {
      await api("/api/p/yt/settings", { method: "POST", quiet: true, body: { set: vals } });
      // one changed again meanwhile still has to go
      for (const k of names) if (same(settings[k], vals[k])) dirty.delete(k);
      note();
    } catch { /* kept as dirty: sent at the next change or the next visit */ }
  };
  const flush = () => { clearTimeout(timer); timer = 0; return push(Object.fromEntries([...dirty].map((k) => [k, settings[k]]))); };
  addEventListener("settings", (e) => {
    const k = e.detail;
    if (quiet || !(k in defaults) || DEVICE.has(k)) return;
    dirty.add(k);
    note();                                          // written down first: some changes reload the page at once
    if (ready) { clearTimeout(timer); timer = setTimeout(flush, wait); }
  });
  let r;
  try { r = await api("/api/p/yt/settings", { quiet: true }); } catch { return; }      // a server without this: as before
  if (!r || typeof r.settings !== "object" || !r.settings) return;
  const user = "u:" + (r.user || ""), known = local.get("settingsFor", "");
  const { apply, send } = plan({ mine: { ...settings }, defaults, theirs: r.settings, dirty: [...dirty], known, user });
  if (known && known !== user) dirty.clear();
  quiet = true;
  try { for (const [k, v] of Object.entries(apply)) settings[k] = v; } finally { quiet = false; }
  for (const k of Object.keys(apply)) dirty.delete(k);
  for (const k of Object.keys(send)) dirty.add(k);
  note();
  ready = true;
  const kept = local.set("settingsFor", user);
  if (Object.keys(apply).length) applied(Object.keys(apply), known !== user, kept);
  await flush();
}
