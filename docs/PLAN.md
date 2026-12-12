# TG Drive — Plan

Personal Android app (Kotlin + Jetpack Compose, Material 3, green/white) that uses your own Telegram
account and a private channel as file storage, via the official TDLib. Built from scratch; for personal use only.

Legend: ✅ done · 🟡 written, waiting for CI / phone check · ⬜ not started

| # | Stage | Contents | Status |
|---|---|---|---|
| 0 | Foundation | Gradle project, theme, icon, CI build with a permanent signing key | 🟡 |
| 1 | In-app updater | Check for a new version, download inside the app, install over the old one | ⬜ |
| 2 | App shell | Navigation, Room database, file-category logic + tests | ⬜ |
| 3 | Telegram | TDLib build, login (phone → code → 2-step), private storage channel, Saved Messages quick save | ⬜ |
| 4 | Transfers | Upload/download, multi-file, progress, resume, foreground service | ⬜ |
| 5 | Large files | Split into parts, upload, rejoin, integrity check | ⬜ |
| 6 | File manager | Categories, search/sort/filter, grid/list, favorites, recents, folders, duplicates | ⬜ |
| 7 | Viewers & players | Photo viewer, audio/video player, background audio, speed, subtitles | ⬜ |
| 8 | Archives & PDF | ZIP create/extract, RAR extract, password archives, PDF reader | ⬜ |
| 9 | Protection | PIN/biometric, delete confirmation, backup/recovery, missing-file detection | ⬜ |
| 10 | Polish | Light/dark, settings, cache management, error/empty states | ⬜ |

## How "tested" is defined
I work in a sandbox with no Android SDK, emulator or Telegram login. A stage is ✅ only after
(1) the GitHub Actions run is green and (2) you confirm it on your phone.

## Why the signing key matters
Android installs an update over an existing app only if the new APK has a higher `versionCode` and is signed
with the same key. CI sets `versionCode` from the run number and signs with one permanent key kept in GitHub
Secrets. See `docs/MANUAL_STEPS.md`.

## Rules
1. No secrets in the repository, ever.
2. One stage at a time; each ends with a green CI build.
3. Anything that needs you goes in `docs/MANUAL_STEPS.md`.
