// Playback speed (#367): every video starts at the default speed (settings.speed). A speed picked while
// watching is for that video only: it is kept in this tab, so the same video loaded again (a reload after an
// error, the page reloaded) keeps it, and the next video starts at the default speed again. With "remember
// playback speed" a pick becomes the default speed as well. No imports and no DOM, so Node can test it.
export const SPEEDS = [0.25, 0.5, 0.75, 1, 1.25, 1.5, 1.75, 2];

const rate = (r) => (Number.isFinite(+r) && +r > 0 ? +r : 0);

/** The rate a video starts at: the speed picked for this same video ({ id, r }), else the default speed, else 1.
 *  [list]: the playlist with a speed of its own it plays from ("" none): a pick made elsewhere doesn't count there. */
export function startRate(id, def, picked, list = "") {
  return (picked && picked.id === id && (picked.l || "") === list && rate(picked.r)) || rate(def) || 1;
}

/** Whether a rate change is a speed the viewer picked. Not one: while a video is still loading (loading resets
 *  the rate), while held down for 2x, a rate of 0 (the player waiting for data) or one that didn't change
 *  (a late event for the rate the load set). */
export function isPick(r, last, { loading = false, held = false } = {}) {
  return !loading && !held && rate(r) > 0 && r !== last;
}

/** The pick kept in sessionStorage ('{"id":"…","r":1.5}'); null for anything else, e.g. an older plain number. */
export function readPick(s) {
  try {
    const p = JSON.parse(s);
    return p && typeof p === "object" && typeof p.id === "string" && rate(p.r) ? { id: p.id, r: rate(p.r), ...(p.l ? { l: String(p.l) } : {}) } : null;
  } catch {
    return null;
  }
}

/** Celevision: the speed kept for a playlist (settings.plSpeed: {"<playlist id>": 1}); 0 = none, its videos start at the
 *  default speed. "WL" is Watch later and "LL" the liked videos, as in the page's links. */
export function listRate(map, id) {
  const r = map && id && Object.hasOwn(map, id) ? +map[id] : 0;
  return r >= 0.25 && r <= 8 ? r : 0;
}

/** the playlists that can keep one: not the queue, a mix or a channel's tab played as a list */
export const keepsRate = (id) => !!id && id !== "QUEUE" && !/^(CH:|RD)/.test(id);

/** [map] with playlist [id] at speed [r] (0: none) */
export function withListRate(map, id, r) {
  const o = { ...map };
  if (rate(r)) o[id] = rate(r); else delete o[id];
  return o;
}
