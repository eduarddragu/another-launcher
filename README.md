<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/banner-dark.svg">
  <img alt="(Another) Launcher" src="docs/assets/banner-light.svg" width="100%">
</picture>

<p>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/badges-dark.svg"><img alt="Kotlin 2.4 · UI: Jetpack Compose · Android 14+ · Internet: not even asked · License: GPL v3" src="docs/assets/badges-light.svg"></picture>
  <a href="https://eduarddragu.dev"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/assets/badge-by-dark.svg"><img alt="By eduarddragu.dev" src="docs/assets/badge-by-light.svg"></picture></a>
</p>

**(Another) home screen, where my habits, reminders and ledger are a tap away and Instagram takes the long way round.**

Most launchers make everything quick to open, Instagram included. Here only the useful things are quick: the next habit, the shopping list and a new reminder, straight from the apps I'd already built. Instagram gets the long way round, and I get asked why.

> Built for one Pixel, installed as a sideloaded APK. Sibling of [(Another) Habit Tracker](https://github.com/eduarddragu/another-habit-tracker), [(Another) Reminder App](https://github.com/eduarddragu/another-reminder-app) and [(Another) Ledger](https://github.com/eduarddragu/another-ledger), same palette.

## Screens

Light and dark, both native. The light ones are here.

<p align="center">
  <img src="docs/assets/screenshots/home.png" width="150" alt="Home: the clock in its orbit, the next event, the shopping list, today's habits and the apps">
  <img src="docs/assets/screenshots/session.png" width="150" alt="The habit tracker, opened by Start on Home: a planet with 30 minutes left and today's topic">
  <img src="docs/assets/screenshots/add.png" width="150" alt="A quick reminder: one line, with Set time or place and Sort it later">
  <img src="docs/assets/screenshots/apps.png" width="150" alt="Every other app, by letter, with the letters along the edge">
  <img src="docs/assets/screenshots/ask.png" width="150" alt="The question: what are you opening it for, with a habit offered instead">
</p>
<p align="center"><sub>Home · A session, from Home · A quick reminder · Everything else · The question</sub></p>

## What it does

**Asks before the time sinks.** Instagram, TikTok, Facebook, Reddit, X, Threads and Snapchat aren't in the list. Searching for one, or tapping the button under the list, gets a question first: what am I opening it for? It says how many times I already did today, how long I've been in there, and offers the next habit instead. Holding any app in the list adds it to this group or takes it out.

**Puts the day on top.** The time sits inside a twelve-hour orbit, with a planet as its hand and the next alarm under it. Next to it are the date, the next event and a dot for each one in the days ahead. A tap opens the clock or the calendar.

**Shows what's due.** The reminder that's due, or the list for the shop I've just walked into, with Done or Open right there. "Add" takes a line in a hurry: when and where can wait. Until I sort it, that line shows here too, and from two on, how many are waiting.

**Starts the next habit.** The next one still open, study first, and Start begins its session. There's a circle for each, filled once it's done.

**Keeps money quiet.** The ledger has a tile and never shows a figure.

**Bends to the apps I use.** Three rows of tiles, with every icon redrawn in one colour. Holding a tile and dragging it moves it, and Resize makes it up to four columns wide. Several apps for the same job can share one tile: a tap asks which, or shows them side by side when the tile is wide enough.

**Lists the rest by letter.** A swipe up and the search is ready to type in, or a slide along the letters on the right edge. Search ignores accents, and Go opens the first result. It also does sums: type "12,50*3" and a tap copies the result.

It can't do everything: a notification still opens its app directly, because a launcher only sees what goes through it.

## Under the hood

- Kotlin, Jetpack Compose and Material 3, in the palette of [eduarddragu.dev](https://eduarddragu.dev). Type is Outfit, DM Sans and Geist Mono, bundled under the SIL Open Font License (`app/src/main/assets/licenses/`).
- Reminders and habits come straight from the sibling apps on the phone, through content providers that only answer apps signed with the same key. Without a sibling its tile isn't there, and the rest works the same.
- Icons are turned into one-colour drawings on the phone, from the app's own monochrome icon or from what stands out in the full-colour one.
- The logic that matters (search, the tiles and their sizes, the icons, what comes next) is plain Kotlin with unit tests.

```
app/src/main/java/dev/eduarddragu/anotherlauncher/
├── domain/     pure logic: search, tiles and groups, icons, what comes next
├── data/       installed apps, what's on Home, events, what the siblings share
├── ui/         Compose screens: Home, the app list, the question
└── theme/      palette and type
```

## Build and install

You need JDK 17 or later, the Android SDK, and a phone with USB or wireless debugging on.

```bash
scripts/install.sh            # release build, installed in place
scripts/install.sh debug      # debug build
./gradlew testDebugUnitTest   # unit tests, on the JVM
```

Then make it the home screen, from Settings > Apps > Default apps > Home app or with:

```bash
adb shell cmd package set-home-activity dev.eduarddragu.anotherlauncher/.MainActivity
```

The same setting brings the old one back.

### Signing

The build reads a personal key from `~/.gradle/gradle.properties`, with the same `aht.*` names as its siblings:

```properties
aht.storeFile=/absolute/path/to/your-key.jks
aht.storePassword=...
aht.keyAlias=...
aht.keyPassword=...
```

To see reminders and habits on Home, sign all the apps with that one key and install the siblings first. Without a key the build uses the debug one, which is fine for trying it out; the install script refuses it, because the phone would reject it as an update.

## Permissions

| Permission | Why |
|---|---|
| Calendar | the next event. Asked for from the calendar tile, and everything else works without it |
| Usage access | the minutes already spent in an app, in the question. Given by hand in Settings > Apps > Special app access; without it the question only counts the times |
| Set alarms | opens the clock app on its alarms |

## Privacy

There's no internet access, so nothing leaves the phone from here. No accounts, no analytics. The apps on Home and the ones kept out of sight are saved in the app's own settings, which Android can include in its backup to the Google account.

## License

[GPL v3](LICENSE). Take it, change it, ship your own version, as long as yours stays open too. The bundled fonts keep their own SIL Open Font License.
