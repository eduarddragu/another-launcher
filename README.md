# (Another) Launcher

**(Another) home screen, built for me: the day at a glance, the few apps I use, and a question before Instagram.**

Most launchers make it quicker to open things. This one makes the useful things quick and the time sinks a little slower.

> Built for one Pixel, installed as a sideloaded APK. Sibling of [(Another) Habit Tracker](https://github.com/eduarddragu/another-habit-tracker), [(Another) Reminder App](https://github.com/eduarddragu/another-reminder-app) and [(Another) Ledger](https://github.com/eduarddragu/another-ledger), same palette.

| Home | Every app | The question |
|---|---|---|
| ![Home](docs/assets/screenshots/home.png) | ![App list](docs/assets/screenshots/apps.png) | ![The question](docs/assets/screenshots/ask.png) |

## What it does

- **The day on top.** The time, with a planet as the hand of a twelve-hour orbit, the next alarm, the date and the next event. Tap one to open the clock or the calendar.
- **One thing next.** A reminder that's due, or the list for the shop I've just walked into, with Done or Open. Otherwise the next habit still open, study first, and Start begins its session. The tile goes quiet when there's nothing left.
- **Habits at a glance.** A circle each, filled once it's done. Tap one for its page.
- **Up to 16 tiles, one colour.** Colour marks the alarm, the next event and the siblings' names. App icons are redrawn in a single tint, never bright. Hold a tile to move or remove it.
- **Groups.** One tile for several apps that do the same thing: tap Email, then pick Gmail or Proton. Hold a tile to make or edit one.
- **Everything else, by letter.** Swipe up. What's already on Home isn't repeated, but search finds it. Search ignores accents, and Go opens the first result.
- **Kept out of sight.** Instagram, TikTok, Facebook, Reddit, X, Threads and Snapchat aren't listed. Search for one, or tap the line under the list, and it asks what you're opening it for, says how often you did today from here, and offers the next habit instead. Hold any app in the list to add or remove it from this group.

A notification still opens an app directly: a launcher only sees what goes through it.

## Install

```bash
scripts/install.sh
adb shell cmd package set-home-activity dev.eduarddragu.anotherlauncher/.MainActivity
```

To go back, pick another one in Settings > Apps > Default apps > Home app.

## Under the hood

Kotlin, Jetpack Compose and Material 3. No network access. Reminders and habits come from the sibling apps on the phone, which only answer apps signed with the same key. The only permission it asks for is the calendar, from the calendar tile, and it works without it. Type is Outfit, DM Sans and Geist Mono (SIL Open Font License, in `app/src/main/assets/licenses/`).

Licensed under the [GPL 3.0](LICENSE).
