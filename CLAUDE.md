# CLAUDE.md

Personal Android launcher (Kotlin, Jetpack Compose, Material 3). Sibling of `another-habit-tracker`, which is the reference for design and build conventions.

## Rules

- Never commit signing material, personal data or screenshots of the owner's own Home.
- Never change `applicationId` (`dev.eduarddragu.anotherlauncher`) or the signing setup: either one breaks in-place updates.
- Don't commit or push unless explicitly asked.
- Code, comments, docs and UI strings in English. Plain prose, no em dashes.
- This is the phone's home screen: nothing in it may crash. Anything that touches another app or a provider goes through `LauncherModel.start` or its own `runCatching`.
- It exists so that opening Instagram takes a decision. No feeds, badges, bright icons or anything else that invites a look.

## Layout

- `domain/Launcher.kt`: pure Kotlin, unit tested (search, letters, the tiles of Home and their groups, the clock's orbit, opens per day).
- `domain/Glyph.kt`: turns a full-colour icon into a one-colour drawing when an app has none, and centres every icon at the same size. Unit tested.
- `data/LauncherModel.kt`: installed apps (`LauncherApps`, the main profile only), what's on Home and what's kept out of sight (SharedPreferences), icons, and every way of opening something. `data/Glance.kt`: next alarm and next event.
- `domain/Today.kt`, `data/Siblings.kt`, `ui/Siblings.kt`: what the siblings share (their `GlanceProvider`, behind a signature permission), what comes next (`Today.next`, tested) and its tiles. A sibling that's missing or too old falls back to a tile that only opens it. The model watches both providers and Home reads again every minute.
- `ui/`: `Home`, `AppList`, `Ask` (the question), `Group` (the chooser and the editor), switched in `Launcher.kt` by `LauncherModel.screen`. `MainActivity` goes back to Home on stop and on the home button.
- Home never scrolls: rows share the height by weight, up to `MAX_HOME` tiles.
- Colour is for the alarm, the day and its next event, the siblings' names, and what's next (ember for a reminder, butter for a habit). Everything else, the ledger included, stays in the text colour.
- Outfit replaces the siblings' Cormorant Garamond for titles and numbers, on purpose. At night titles are a step thinner and the text a little darker than the siblings': large near-white text glares.

## Next

A time limit for each reason in the question, enforced by the habit tracker's Scroll Guard. Until it works, the question shows no minutes.

## Build and device

- `scripts/install.sh [release|debug]` builds, installs with `adb install -r` and launches. Bump `versionCode` for every build installed on the phone.
- Try changes on the emulator first (AVD `launcher`, always `adb -s emulator-5580`): a broken home screen is a bad thing to find on the phone. If it happens there, `adb shell cmd package set-home-activity` brings back another launcher.
