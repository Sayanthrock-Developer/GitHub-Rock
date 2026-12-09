# Copilot Fusion in GitHub Rock

Copilot Fusion is GitHub's intelligent runtime model router and orchestrator in
official Copilot clients. Selecting Copilot Fusion is not selecting one fixed
model: Copilot chooses suitable models and, when needed, an execution pattern
(single, cascade or critique) for each task. Fusion Standard, Fusion High and
Fusion Max trade off cost, latency, quality and capability. Availability
depends on the user's Copilot plan and administrator/model policies.

## Supported API finding

As checked on 2026-12-09:

- GitHub documents Copilot Fusion in official clients including VS Code,
  Visual Studio, Copilot CLI, the GitHub Copilot app, JetBrains IDEs,
  GitHub.com and GitHub Mobile.
- The Copilot SDK drives a native Copilot runtime/CLI for desktop and server
  style applications. It does not provide a supported Android runtime that
  GitHub Rock can embed.
- GitHub Models, the former separate inference API, was fully retired on
  2026-07-30, including its playground, catalog and inference API.
- No supported public API was found for a third-party Android app to send a
  prompt to Copilot Fusion with a user's GitHub session token.

GitHub Rock must not scrape or reverse-engineer private Copilot endpoints,
embed secrets, or fake Copilot responses.

## What GitHub Rock does

The All GitHub screen includes a Copilot Fusion entry. The Copilot Fusion
screen provides a persisted model picker for Fusion Standard, Fusion High,
Fusion Max, or choosing a specific model in official Copilot. The user can
write and copy their request, then open official Copilot at
<https://github.com/copilot>, select the saved Fusion effort in the official
model picker, paste the request and send it. Guest users are told to sign in
with an account that has Copilot access.

This is an honest handoff to the supported official client, not an in-app
Copilot chat pretending to run Fusion locally.
