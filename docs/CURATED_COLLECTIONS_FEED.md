# Curated Collections feed

The Premium Upgrade Curated Collections shelf (Explore → Curated
Collections) loads real curated entries from, in order:

1. The GitHub Rock backend `GET /v1/collections`, when a backend endpoint
   is configured.
2. The published feed in this repository:
   `cached-data/collections/collections.json`, served from
   `https://raw.githubusercontent.com/Sayanthrock-Developer/GitHub-Rock/main/cached-data/collections/collections.json`.
3. The last good payload cached on the device.
4. The bundled snapshot shipped in the app at
   `app/src/main/assets/collections/collections.json`, so the shelf loads
   even before the published feed is reachable.

## Where the data comes from

Entries come from the curated seed in
`cached-data/collections/collections_seed.json` (owner/name plus a short
curator note, across the ten collection categories). Each entry in the
published/bundled `collections.json` was verified against the live GitHub
repository on 2026-12-16: name, description, language, stars, forks,
topics and update time are GitHub's own values. Seed entries whose
repository had been renamed or removed were dropped, not guessed. There
are no sample or placeholder entries.

## Limits

- This snapshot carries repository metadata only. It does not assert a
  latest release, version, package name or installable asset, so cards
  show "No verified installable release asset yet" and offer Open / Track
  / Bookmark rather than a download. Nothing is invented to fill those
  fields.
- Stars and descriptions are as of the verification date above; they
  refresh when the feed is regenerated.
- Regeneration: run the backend-data generator
  (`scripts/generate_collections.py`, which validates every seed entry
  against the GitHub repository and its latest release) with a GitHub
  token, then replace both `collections.json` copies. That refresh also
  adds verified latest-release assets, which enables per-asset downloads
  and the Android-installable filter.
