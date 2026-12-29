# GitHub Pages — one site

The website is one free GitHub Pages deploy:

- `/` — SEO/search landing page (`docs/index.html`), with `sitemap.xml`
  and `robots.txt`.
- `/web/` — installable PWA companion (`web/`), for Windows, Mac,
  iPhone/iPad, Android and Linux install.
- Analytics scripts are wired into both pages, consent-gated, with an
  empty measurement ID: nothing is counted until the owner creates a
  GitHub-Rock GA4 property and fills the ID (see `docs/ANALYTICS.md`).
  The ROCK CHAT measurement ID must not be reused.
- No custom domain and no `CNAME` file.

## Why a workflow copy lives here

The Muse GitHub App does not have the `workflows` permission, so it
cannot create or update `.github/workflows/pages.yml` (GitHub returns
403). The exact replacement workflow is therefore kept at
`docs/pages-workflow.yml`. It assembles `_site/` (landing page +
sitemap + robots + analytics at the root, PWA + analytics under
`web/`), validates it, and deploys it with GitHub Pages actions.
The old workflow on `main` still points at a missing `site/` folder
and requires a `site/CNAME` that does not exist, so it cannot deploy
this site.

## Owner steps (free, one time)

1. Replace `.github/workflows/pages.yml` with the contents of
   `docs/pages-workflow.yml` (GitHub web editor or a local clone push),
   then delete `docs/pages-workflow.yml` if you like.
2. Repository Settings → Pages → Build and deployment → Source:
   **GitHub Actions**.
3. Merge this change (or run the workflow manually) and open
   `https://sayanthrock-developer.github.io/GitHub-Rock/` and
   `https://sayanthrock-developer.github.io/GitHub-Rock/web/`.
