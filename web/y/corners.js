// TubeHaus+: square corners (Settings -> TubeHaus+ -> Corners). A plain script in the head, right after the stylesheets,
// so the first paint is square already. It reads the stylesheets rather than listing what is rounded, so what a new
// TubeHaus version adds follows too. What is a circle (pictures of people, round buttons) stays one, and so do the
// switches and sliders, which are told apart by their shape. A TV's own layout is left as it is.
(function () {
  var KEEP = /\.sw\b|\.tg\b|slider|range|html\.tv/;
  var was = [];      // [rule's style, what it had], to put back
  function each(rules) {
    for (var i = 0; i < rules.length; i++) {
      var r = rules[i];
      if (r.selectorText && r.style) {
        var v = r.style.getPropertyValue("border-radius");
        if (v && v.indexOf("%") < 0 && !/^0(px)?$/.test(v) && !KEEP.test(r.selectorText)) {
          was.push([r.style, v, r.style.getPropertyPriority("border-radius")]);
          r.style.setProperty("border-radius", "0px", r.style.getPropertyPriority("border-radius"));
        }
      }
      if (r.cssRules && r.cssRules.length) each(r.cssRules);
    }
  }
  window.thCorners = function (square) {
    while (was.length) { var w = was.pop(); w[0].setProperty("border-radius", w[1], w[2]); }
    document.documentElement.classList.toggle("square", square);
    if (!square) return;
    for (var i = 0; i < document.styleSheets.length; i++) {
      try { each(document.styleSheets[i].cssRules || []); } catch (e) { /* another site's: not ours to read */ }
    }
  };
  var s = {};
  try { s = JSON.parse(localStorage.getItem("yt.settings") || "{}") || {}; } catch (e) { }
  if (s.corners !== "round") window.thCorners(true);
})();
