# Existing options audit (2026-12-28)

Checked the existing options on current main for dead, unwired or fake
behaviour, excluding work already in draft PRs #560 (Komi audit fixes) and
#561 (exact-time release alerts). No option was removed and no competitor
code was copied.

## Fixed in this change

1. **"Show remote images" OFF did not stop images everywhere.** It only hid
   images on Home, Explore and the repository artwork components. Avatars in
   the account switcher, profile, logout sheet, repository hub/showcase and
   images inside README/issue/pull-request Markdown still loaded, and the
   per-category, Wi-Fi-only and animation settings were stored but never
   read by any image loader. A Coil/OkHttp interceptor
   (`RemoteImagePolicy`) now enforces the saved settings on every image
   request: global OFF, per-category override, Wi-Fi-only on metered
   networks, animated GIF blocking, and cache off (`no-cache`/`no-store`).
2. **Translator settings only affected the settings sample.** Provider,
   target language and auto-translate choices were used only by the sample
   text on the Translator settings screen. Issue bodies and issue comments
   on the Issues screen, and the issue body in the repository issue dialog,
   now use `ContentTranslateText`, wired to the saved settings: auto-translate
   runs only when the user turned it on, otherwise a Translate button is shown.
   README and release notes already had their own manual translation.
3. **Remote-image quality and size were stored but never applied or
   selectable.** Appearance now shows Image quality (Low/Balanced/High) and
   Avatar image size (Small/Medium/Large) under "Show remote images", wired
   to the saved settings. `RemoteImagePolicy` combines them (size base
   64/128/256 px, Low halves it, High doubles it, capped 32–512) and sets
   that as the `s=` parameter on GitHub avatar URLs
   (`avatars.githubusercontent.com` / `avatars.*` hosts) in the image
   interceptor. Limit, stated plainly: other hosts have no standard size
   parameter, so quality/size do not change repository artwork or Markdown
   images; no parameter is invented for them.
4. **Unknown branch protection was shown as "not protected".** Any failure
   (no access, rate limit, network) fell back to `false`. Protection is now
   tri-state: protected / confirmed not protected (404) / could not be
   checked, and the editor says so honestly. Changes still always use a new
   branch and pull request either way.

## Fixed in follow-up (2026-12-30)

- Pull-request description, pull-request comments and review bodies, and
  comments in the repository issue dialog now have a real translate action
  wired to the saved translator settings (auto-translate included). The
  original stays visible as before — the pull-request description keeps its
  rendered Markdown formatting and images — and the translated text appears
  below it without duplicating the original as plain text.

## Still open (not changed here)

- (Fixed 2026-12-30) `UnifiedSearchScreen` is now reachable: Explore →
  "Search all GitHub", and the `githubrock://search` deep link. Existing
  Explore search and cards are unchanged.
- (Fixed 2026-12-30) Remote-image shape and placeholder are now selectable
  in Appearance (Avatar shape / Avatar placeholder) and applied by
  `GitHubAvatar`: Rounded / Square / Adaptive (theme shape), and
  Initials / Icon / None while loading, on error, or with images off.
- Projects/Packages/Codespaces/Security deeper screens remain the known
  #508/#509 placeholder gaps; paid billing/Codespaces/Copilot cannot be
  made free-real.

## Phone test

- Settings → Customize → Show remote images OFF: open profile, account
  switcher, a repository README with images — no remote image should load;
  turn it back ON and images return.
- Settings → Customize → Image quality / Avatar image size: pick Low +
  Small, then High + Large, reopening a profile or list with avatars each
  time — avatar sharpness/data use should change; other images unchanged.
- Translator settings: pick a target language, open an issue — Translate
  button works; turn auto-translate ON and reopen — it translates by itself.
- Open a pull request: Description tab keeps its Markdown/images and the
  Translate button below shows the translation; comments and review bodies
  on the Overview tab, and comments in a repository issue dialog, translate
  the same way, and Show original / Show translated and Copy still work.
- Open a file for editing in a repository you cannot administer: the editor
  must not claim the branch is unprotected when the check fails.

Update (2026-12-30): quality, size, shape and placeholder are all now
selectable in Appearance and applied to GitHub avatars (see item 3 above
and the fixed bullets).
