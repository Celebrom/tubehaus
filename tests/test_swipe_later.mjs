// a video pulled left into Watch later (web/y/swipelater.js): only a clear pull to the left is taken from the page
import assert from "node:assert";
import { readFileSync } from "node:fs";
const src = readFileSync(new URL("../web/y/swipelater.js", import.meta.url), "utf8");
const direction = new Function(`return ${src.match(/export const direction = (.*);/)[1]}`)();
assert.equal(direction(-3, 2), "");
assert.equal(direction(-40, 5), "left");
assert.equal(direction(-20, 40), "other");   // scrolling
assert.equal(direction(40, 5), "other");
console.log("swipe later: ok");
