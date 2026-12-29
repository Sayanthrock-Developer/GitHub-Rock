# Search visibility (SEO)

Goal: when people search for a GitHub Android app, GitHub Rock should be easy to
find — on Google and inside GitHub search.

**Honest limit first:** nobody can guarantee the top result. Search ranking
depends on links, stars, downloads, reviews, and time. This page lists the
real, free steps that help; it does not promise a position.

## Done in this change

- `docs/index.html` — a GitHub Pages-ready landing page (English) with a clear
  title, meta description, canonical URL, Open Graph / Twitter cards, and
  SoftwareApplication structured data (JSON-LD).
- `docs/sitemap.xml` and `docs/robots.txt` pointing at that page.
- README first lines rewritten with the words people actually search for:
  "free, open-source GitHub client for Android", plus a Website link.

## Owner steps (repository settings — cannot be done in a pull request)

1. **GitHub Pages:** Settings → Pages → Build and deployment → Source:
   **GitHub Actions**. The Pages workflow assembles one site: this landing
   page, `sitemap.xml` and `robots.txt` at the root, and the installable
   PWA companion under `/web/`. The site then lives at
   `https://sayanthrock-developer.github.io/GitHub-Rock/` and the web app at
   `https://sayanthrock-developer.github.io/GitHub-Rock/web/`.
   No custom domain / CNAME is configured.
2. **Repository description** (short, keyword-rich; the current one is long):
   `Free open-source GitHub client for Android — repos, issues, PRs, Actions, release APK downloads and app updates. Kotlin + Jetpack Compose.`
3. **Website field:** set it to the Pages URL above.
4. **Topics** (max 20; remove `gitlab` — GitLab login was removed, so the
   topic misleads searchers):
   `android`, `android-app`, `apk-downloader`, `apk-installer`, `app-updates`,
   `codeberg`, `developer-tools`, `forgejo`, `gitea`, `github`,
   `github-actions`, `github-android`, `github-api`, `github-client`,
   `github-releases`, `github-rock`, `jetpack-compose`, `kotlin`,
   `material3`, `open-source`
5. **Social preview image:** Settings → General → Social preview. Upload a
   1280×640 image with the app name and a phone screenshot; it is what search
   and chat apps show when the link is shared.
6. **Google Search Console** (free): add the Pages URL as a property, verify,
   then submit `sitemap.xml`. This only asks Google to index the page faster;
   it does not buy a ranking.

## What actually moves ranking over time

- Real users, stars, forks, and issues answered.
- Links from real places: release notes, store listings that index GitHub
  releases, blog posts, videos, and the project website.
- Fresh releases with clear titles (for example "GitHub Rock v0.3.1 — Android
  GitHub client") and screenshots in the README.
- Never keyword-stuff, buy links, or fake stars — search engines demote that,
  and it breaks trust.
