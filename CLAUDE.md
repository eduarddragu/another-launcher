# CLAUDE.md

Personal Android launcher (Kotlin, Jetpack Compose, Material 3). Sibling of `another-habit-tracker`, which is the reference for design and build conventions.

## Rules

- **This repository is public.** Never commit signing material, personal data or screenshots of the owner's own Home.
- Never change `applicationId` (`dev.eduarddragu.anotherlauncher`) or the signing setup: either one breaks in-place updates.
- Don't commit or push unless explicitly asked.
- Code, comments, docs and UI strings in English. Plain prose, no em dashes.
- This is the phone's home screen: nothing in it may crash. Anything that touches another app or a provider goes through `LauncherModel.start` or its own `runCatching`.
- It exists so that opening Instagram takes a decision. No feeds, badges, bright icons or anything else that invites a look.

## Layout

- `domain/Launcher.kt`: pure Kotlin, unit tested (search, letters, the tiles of Home and their groups, the clock's orbit, opens per day).
- `domain/Sum.kt`: the calculator in the search, unit tested. Null for anything that isn't a sum, and it never throws.
- `domain/Glyph.kt`: turns a full-colour icon into a one-colour drawing when an app has none (what stands out from its background layer, or from the colour or gradient at its edge; the model draws the app's initial when that fails), drops shadows, and centres every icon at the same size. The few it can't save are drawn by hand (`DRAWN` in the model). Unit tested. Tune it on real icons, many at once: a fix for one easily spoils another.
- `data/LauncherModel.kt`: installed apps (`LauncherApps`, the main profile only), what's on Home and what's kept out of sight (SharedPreferences), icons, and every way of opening something. `data/Glance.kt`: next alarm, events, and an app's time in front today, from Android's usage events and not from the Scroll Guard, which adds the guarded apps together and stops counting once the habits are done (`timeInFront`, tested).
- `domain/Today.kt`, `data/Siblings.kt`, `ui/Siblings.kt`: what the siblings share (their `GlanceProvider`, behind a signature permission), what comes next (`Today.next`, tested) and its tiles. A sibling that's too old or doesn't answer falls back to a tile that only opens it; one that isn't installed has no tile. The model watches both providers and Home reads again every minute.
- `ui/`: `Home`, `AppList` and `Ask` (the question), switched in `Launcher.kt` by `LauncherModel.screen`; `Group` (the chooser and the editor) and `QuickReminder` open over Home and close with the home button. `MainActivity` goes back to Home on stop and on the home button. A swipe up from the bottom edge reaches it only as the home button, so that, made on Home with nothing open over it, opens the list. The list opens with the keyboard up, and a drag or the letters put it away. The list's letters sit in the right margin (`LetterRail`): the list follows the finger, a tick per letter.
- `PlainWallpaper`: a wallpaper in Home's background colour, day and night. The swipe home shows the wallpaper before any launcher but the built-in one, so a picture there flashes by; it's for the home screen only, chosen in Android's own preview.
- Home never scrolls: rows share the height by weight, up to `MAX_ROWS` of `COLUMNS`. A tile is one to four columns wide (`Item.span`), and one that no longer fits its row starts the next (`cells`, tested). A group with a column for each of its apps shows them side by side instead of the chooser. `ui/HomeTiles.kt` places them and lets them be dragged and resized: while one is held only the places change, never the order they're composed in, or the gesture would be lost.
- Colour is for the alarm, the day and its next event, the siblings' names, reminders still to sort, and what's next (an ember tile for a reminder that's due, a butter Start for a habit). Everything else, the ledger included, stays in the text colour.
- Outfit replaces the siblings' Cormorant Garamond for titles and numbers, on purpose. At night titles are a step thinner and the text a little darker than the siblings': large near-white text glares.

## Next

A time limit for each reason in the question, enforced by the habit tracker's Scroll Guard. Until it works, the question promises no limit: its minutes are only those already spent.

## Build and device

- `scripts/install.sh [release|debug]` builds and installs with `adb install -r`. The launcher opens only as Home: started like a normal app it would run twice. Bump `versionCode` for every build installed on the phone. Always install with the script: replacing the app in use as Home can make Android forget the choice, and it sets it again.
- Try changes on the emulator first, at the phone's own size (`wm size 1008x2244`, `wm density 360`) (AVD `launcher`, always `adb -s emulator-5580`): a broken home screen is a bad thing to find on the phone. If it happens there, `adb shell cmd package set-home-activity` brings back another launcher. The swipe from the bottom edge reaches the app twice: `onTopResumedActivityChanged` as it starts, where what's open closes with no animation (Android hides the window and fades it back in), and `onNewIntent` at the end. After touching `MainActivity` or `ui/HomeTiles.kt`, run `scripts/check-gesture.sh`: no unit test covers the swipe from the bottom edge, which Android owns, or the drags.
- README screenshots live in `docs/assets/screenshots/` (540x1111): home, session (the habit tracker, just opened by Start), add, apps, ask, each as `<name>.png` and `<name>-dark.png`; the README shows the light ones, the dark ones are for the site. They come from the emulator with invented events and reminders, never from the phone: `animator_duration_scale` 0, `cmd uimode night no` then `yes`, crop 110px of status bar and 60px of navigation bar. The banner is `docs/assets/banner.py`.
