// Light/dark toggle. Follows the phone/computer setting until the visitor picks one.
(function () {
  var root = document.documentElement, btn = document.querySelector(".theme");
  var mq = window.matchMedia("(prefers-color-scheme: dark)");
  function isDark() { var t = root.getAttribute("data-theme"); return t ? t === "dark" : mq.matches; }
  function sync() {
    var d = isDark(), label = d ? "Switch to light mode" : "Switch to dark mode";
    root.classList.toggle("is-dark", d);
    btn.setAttribute("aria-label", label); btn.title = label;
    document.querySelector('meta[name="theme-color"]').content = d ? "#0B0B0C" : "#FAFAFB";
  }
  btn.addEventListener("click", function () {
    var next = isDark() ? "light" : "dark";
    root.setAttribute("data-theme", next);
    try { localStorage.setItem("theme", next); } catch (e) {}
    sync();
  });
  if (mq.addEventListener) mq.addEventListener("change", sync);
  sync();
})();
