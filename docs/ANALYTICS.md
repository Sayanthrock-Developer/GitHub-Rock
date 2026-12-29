# Website analytics (Google Analytics)

Goal: see how many people visit the GitHub-Rock website and download the
app, in the Google Analytics app — free, and only with visitor consent.

## Honest state today

- No Google Analytics property exists for GitHub-Rock yet. The ROCK CHAT
  property counts a different app and must not be reused here.
- `analytics-config.js` therefore ships empty. With an empty ID the site
  shows no banner, loads no Google script, and sends nothing.
- The consent code is ready in `docs/analytics.js` (Pages landing page,
  PR #590) and `web/analytics.js` (installable PWA, PR #587). It activates
  only when a measurement ID is filled in and a visitor taps **Allow**.
- Wiring note: `docs/index.html` (#590) and `web/index.html` (#587) are
  not on `main` yet, so this change deliberately does not edit them and
  cannot conflict with those merges. After #587 and #590 merge, add these
  two lines before `</body>` in both index files (same folder):
  `<script src="analytics-config.js"></script>` then
  `<script src="analytics.js"></script>`. Until those lines exist and an
  ID is filled in, analytics is prepared but not counting — do not claim
  otherwise.

## Owner setup (free, one time)

1. Open Google Analytics → Admin → Create → Property, name it
   **GitHub-Rock**, time zone India (Asia/Kolkata), currency INR.
2. Add a **Web** data stream for the published site URL
   (`https://sayanthrock-developer.github.io/GitHub-Rock/`).
   Keep Ads and Google Signals off; no paid feature is needed.
3. Copy the stream's **Measurement ID** (`G-...`). It is public in page
   source, not a secret key — but do not send keys of any kind in chat.
4. Put that ID in both `docs/analytics-config.js` and
   `web/analytics-config.js`, then merge/publish.
5. Open the site, tap **Allow**, then check Google Analytics →
   Reports → Realtime: 1 active user should appear. That phone/app check
   is the real proof; code alone does not prove counts arrive.

## What is counted (Allow only)

- Page views, country, device type (standard GA4, signals off).
- Fixed click counts where a button carries `data-ga-event`
  (for example `download_apk`, `install_app_click`).
- Never sent: names, GitHub tokens, search words, repository names,
  or anything typed into the app.

## Search note

Analytics does not make the site rank higher in Google search. Search
visibility comes from the Pages site, sitemap, README and topics in
PR #590 (`docs/SEO.md`), plus users, stars, links and time. Nobody can
guarantee the top result.
