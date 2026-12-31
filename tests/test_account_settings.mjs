// node tests/test_account_settings.mjs
// The site's settings follow the account (web/y/accountsettings.js): what a browser takes from the server and sends to it.
import assert from "node:assert/strict";
const bus = new EventTarget();
globalThis.addEventListener = bus.addEventListener.bind(bus);
const { plan, startAccountSettings } = await import("../web/y/accountsettings.js");
const defaults = { theme: "system", speed: 1, startTab: "home", quality: "auto", lang: "auto", cats: ["a"] };
const p = (o) => plan({ mine: { ...defaults }, defaults, theirs: {}, dirty: [], known: "u:me", user: "u:me", ...o });
// a new browser takes the account's
assert.deepEqual(p({ known: "", theirs: { speed: 1.5 } }), { apply: { speed: 1.5 }, send: {} });
// one set up before the account kept any: its choices go up, the account's win, the device's own stay
assert.deepEqual(p({ known: "", mine: { ...defaults, theme: "dark", speed: 2, quality: "720", lang: "fr" }, theirs: { speed: 1.5 } }), { apply: { speed: 1.5 }, send: { theme: "dark" } });
// changed here while the server didn't answer: it goes up instead of being undone
assert.deepEqual(p({ mine: { ...defaults, speed: 2 }, theirs: { speed: 1.5, cats: ["a"] }, dirty: ["speed"] }), { apply: {}, send: { speed: 2 } });
// someone else signs in on this browser: nothing of the last person's stays or goes into their account
assert.deepEqual(p({ known: "u:you", mine: { ...defaults, theme: "dark", speed: 2, quality: "720" }, theirs: { startTab: "subs" }, dirty: ["speed"] }), { apply: { theme: "system", speed: 1, startTab: "subs" }, send: {} });
// a setting of the device never comes down, even when the server has one
assert.deepEqual(p({ theirs: { quality: "144" } }), { apply: {}, send: {} });

// two browsers and a server
const server = {}; let down = false;
const browser = () => {
  const box = {}, o = { ...defaults }, seen = [];
  const settings = new Proxy(o, { set(t, k, v) { t[k] = v; bus.dispatchEvent(Object.assign(new Event("settings"), { detail: k })); return true; } });
  const start = () => startAccountSettings({ settings, defaults, wait: 1, applied: (n) => seen.push(...n),
    local: { get: (k, d) => (k in box ? JSON.parse(box[k]) : d), set: (k, v) => { box[k] = JSON.stringify(v); return true; } },
    api: async (path, r) => { if (down) throw new Error("down"); if (r.method === "POST") Object.assign(server, structuredClone(r.body.set)); return { user: "me", settings: structuredClone(server) }; } });
  return { box, settings, seen, start };
};
const nap = () => new Promise((r) => setTimeout(r, 20));
const a = browser();
await a.start(); a.settings.speed = 1.5; a.settings.quality = "720"; await nap();
assert.deepEqual(server, { speed: 1.5 });
assert.equal(a.box.settingsDirty, "[]");
down = true; a.settings.speed = 2; await nap();
assert.equal(a.box.settingsDirty, '["speed"]');
down = false;
const b = browser(); b.settings.theme = "dark";
await b.start();
assert.equal(b.settings.speed, 1.5);
assert.deepEqual(b.seen, ["speed"]);
console.log("account settings: ok");
process.exit(0);
