/*
 * GitHub-Rock website analytics (Google Analytics 4, consent-gated).
 *
 * Honest state: no GA4 property exists for GitHub-Rock yet, so
 * analytics-config.js ships with an empty measurement ID and this script
 * does nothing at all — no banner, no network request, no cookie.
 * The ROCK CHAT measurement ID must not be reused here; that is a
 * different app and its counts would be mixed up.
 *
 * When the owner creates a free GA4 property for this website and puts
 * its measurement ID (public, visible in page source — not a secret key)
 * in analytics-config.js:
 *   - visitors see an Allow / No thanks banner first;
 *   - gtag.js loads only after Allow, with ads/signals/personalisation off;
 *   - only page views and fixed download/install click counts are sent.
 *     No names, tokens, search words, or repository names are sent.
 */
(function () {
  "use strict";
  var id = window.GITHUB_ROCK_GA_MEASUREMENT_ID || "";
  if (!/^G-[A-Z0-9]{6,}$/.test(id)) return; // not set up yet: stay silent

  var KEY = "github-rock-analytics-consent";
  var choice = null;
  try { choice = window.localStorage.getItem(KEY); } catch (e) { /* private mode */ }

  function loadAnalytics() {
    window.dataLayer = window.dataLayer || [];
    function gtag() { window.dataLayer.push(arguments); }
    window.gtag = gtag;
    gtag("consent", "default", {
      ad_storage: "denied",
      ad_user_data: "denied",
      ad_personalization: "denied",
      analytics_storage: "denied"
    });
    gtag("consent", "update", { analytics_storage: "granted" });
    gtag("js", new Date());
    gtag("config", id, {
      allow_google_signals: false,
      allow_ad_personalization_signals: false
    });
    var s = document.createElement("script");
    s.async = true;
    s.src = "https://www.googletagmanager.com/gtag/js?id=" + encodeURIComponent(id);
    document.head.appendChild(s);
    // Count-only clicks: fixed event names from data-ga-event, no text/URLs.
    document.addEventListener("click", function (ev) {
      var el = ev.target && ev.target.closest
        ? ev.target.closest("[data-ga-event]") : null;
      if (!el) return;
      var name = el.getAttribute("data-ga-event");
      if (/^[a-z][a-z0-9_]{2,40}$/.test(name)) gtag("event", name);
    });
  }

  function save(value) {
    try { window.localStorage.setItem(KEY, value); } catch (e) { /* ignore */ }
  }

  if (choice === "granted") { loadAnalytics(); return; }
  if (choice === "denied") return;

  function showBanner() {
    var bar = document.createElement("div");
    bar.setAttribute("role", "region");
    bar.setAttribute("aria-label", "Analytics consent");
    bar.style.cssText =
      "position:fixed;left:12px;right:12px;bottom:12px;z-index:9999;" +
      "background:#111827;color:#f9fafb;border-radius:16px;padding:14px 16px;" +
      "font:15px/1.45 system-ui,sans-serif;display:flex;gap:12px;" +
      "align-items:center;flex-wrap:wrap;box-shadow:0 8px 30px rgba(0,0,0,.35)";
    var text = document.createElement("span");
    text.textContent =
      "Allow Google Analytics to count visits and downloads? " +
      "No name, token, or search words are sent.";
    text.style.flex = "1 1 220px";
    var allow = document.createElement("button");
    allow.textContent = "Allow";
    allow.style.cssText =
      "min-height:44px;padding:0 20px;border:0;border-radius:999px;" +
      "background:#2f81f7;color:#fff;font-weight:600;cursor:pointer";
    var deny = document.createElement("button");
    deny.textContent = "No thanks";
    deny.style.cssText =
      "min-height:44px;padding:0 20px;border:1px solid #4b5563;" +
      "border-radius:999px;background:transparent;color:#f9fafb;cursor:pointer";
    allow.addEventListener("click", function () {
      save("granted"); bar.remove(); loadAnalytics();
    });
    deny.addEventListener("click", function () {
      save("denied"); bar.remove();
    });
    bar.appendChild(text); bar.appendChild(allow); bar.appendChild(deny);
    document.body.appendChild(bar);
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", showBanner);
  } else {
    showBanner();
  }
})();
