# Epic OS

A home screen (launcher) for Android. Built with plain Java + the framework UI
toolkit — no AndroidX, no Kotlin, no third-party libraries.

**Package:** `com.bouncerz.ui` · **minSdk:** 24 (Android 7.0) · **targetSdk:** 34 · **v1.37**

## Install

1. Copy `dist/EpicOS-1.7.apk` to the phone (USB, Drive, etc.).
2. Open it and allow "install unknown apps" for the file manager / browser you used.
3. Press the Home button and pick **Epic OS**, or tap **Set** on the in-app banner
   (*Settings → Apps → Default apps → Home app* also works).

The app also has a normal launcher icon so you can open it without making it the
default home app. Each version installs over the previous one (same signing key).

## Features

- Live clock, date and time-of-day greeting
- Battery chip with charging indicator
- Home grid: 16 favourites in four rows (one row above the old three), filled by
  dragging apps out of the drawer
- Tablets, foldables and Chromebooks: the same 16 slots reflow to the screen - four
  columns on a phone, six on a mid-size display and eight on a large one - with bigger
  tiles, a wider centred canvas, a roomier drawer and a readable setup column. Rotation,
  split-screen and freeform resizing re-flow the home without losing the layout
- Dock: 5 slots
- A fresh install starts with the essentials already in place: Google, YouTube, Gmail,
  Maps, Photos, Play Store, Calendar and Settings on the first page, and phone, messages,
  Chrome and camera in the dock. Everything else waits in the drawer until you drag it out
- App drawer: alphabetical grid of every launchable app, with instant filtering
- Long-press menus: Open, App info, rename, change icon, add/remove from home or dock,
  put in folder, reset name & icon
- Drag to rearrange: long-press a home or dock icon and drag it onto another slot
  (home ↔ dock works too). Holding an icon without moving it opens the same menu as the
  drawer: Open, App info, rename, change icon, hide, lock, put in folder and **remove from
  home** — a small wobble of the finger still counts as a hold, not a move
- Paged home screens: up to 16 apps per page; adding an app when every page is full
  creates a new page, and you swipe sideways or tap the dots to change pages
- Folders: long-press an app → "Put in folder" (or drag an app straight onto an
  existing folder). Tap a folder to open it, long-press it to rename or remove it
- Self-installing updates: a newer build downloads itself when the launcher checks the
  built-in feed, then Android's own install confirmation appears. A status strip under
  the top row shows the percentage, then *ready to install*; if anything goes wrong it
  turns into **manual install** so the new version can still be fetched and opened by hand
- Notepad: a real **Notepad** tile in the app drawer (and Settings -> Tools -> Notepad)
  keeps plain notes - a title and a message - in the app's own storage, deletes them on
  request, and needs no account or sync
- Snappy returns: coming back to the launcher no longer re-scans every installed app,
  and images decode off the UI thread, so screens appear without a black pause
- Rename any app and give it its own icon image; the home screen, dock and app drawer
  all show the custom name/icon, and either can be reset per app or all at once
- Enter in search asks where to go: **Search here** opens the built-in browser (DuckDuckGo
  results inside the app), **Search on Chrome** hands the query to Chrome (or any installed
  browser when a device has no WebView)
- Ships with its own Epic wallpaper behind home and a yellow accent; both are only
  defaults, and Settings changes them like any other background or colour
- Accent colour wheel in Settings: pick any hue and brightness, not just the presets,
  or type the hex code straight in and the wheel follows,
  with light/dark mode - everything persisted across restarts
- Crop & zoom editor: after picking an image you can pinch to zoom and drag to move
  it inside one screenful; reopen it from Settings → Background → "Crop & zoom image…".
  The launcher preview, home screen and lock screen all use the same crop
- Wallpaper tint slider blends the accent colour into the launcher's own background;
  the tint never reaches the phone's wallpaper
- "Apply to phone wallpaper" (on by default) writes the picked image to the real
  Android wallpaper whenever you pick or crop one. The image is centre-cropped to
  exactly one screenful first, so the phone's home screen and lock screen match the
  launcher instead of being zoomed or pushed off-centre
- The bundled Epic wallpaper is written to the phone's home and lock screens once on
  first run, so the whole phone matches the launcher; a wallpaper set from anywhere
  else afterwards is never overwritten
- Quick controls: tap the toggles button in the top strip (or the battery chip, swipe down on
  home, or Settings → Tools) for the torch,
  a media volume slider, the live battery level, and one-tap routes to the phone's own
  Wi-Fi, Bluetooth, airplane mode, battery saver and location screens
- Style settings: 24-hour clock, battery chip on/off, icon tile shape (rounded / circle /
  squircle), reset
- Swipe up anywhere on the home screen opens the app drawer; swipe down closes it
  (only from the top of the app list, so scrolling back up never dismisses it)
- Filter the drawer with the **Apps / Locked / Hidden** row above the grid: Apps is every
  unhidden app, Locked is only the apps behind the lock PIN, and Hidden asks for that PIN
  before showing the hidden ones; closing the drawer hides them again
- Back and the Home key close the drawer instead of leaving the launcher

All choices persist in SharedPreferences.

## Updates

Epic OS checks its update feed on launch (at most once every 30 minutes) and, when a
newer build is published, **downloads it by itself** - there is no download prompt. A
status strip appears under the top row and follows the work:

| Strip | Meaning |
| --- | --- |
| *Downloading update · 42%* | the APK is being fetched; tap for details or to cancel |
| *Update 1.38 ready to install* | downloaded; Android's installer opens on its own, tap to reopen it |
| *Allow installs to finish updating* | Android 8+ needs the "install unknown apps" switch once |
| *Update failed — manual install* | the automatic route failed; tap it for **Install manually**, **Download again** or **Skip this version** |

The tap-opened sheet is also where **Install manually** lives: it opens the APK link in
your browser, so you download it and open the file yourself. Nothing to set up, no link
to paste: the feed address is built into the app, and Settings -> Tools carries an **Update
notifications** switch and a **Check for updates** row for a manual look.

Android always asks you to confirm the install - a sideloaded app cannot silently replace
itself - so the last step is the system's own "do you want to update this app" screen,
which Epic sends you to as soon as the download finishes.

### For whoever cuts the release

Bump `VERSION_NAME` / `VERSION_CODE` in `build.sh`, run `./build.sh`, then
`python3 tools/make_feed.py "notes"` to stage the new APK and `latest.json` in `site/`,
and deploy that folder. The feed lives at
`https://site-c0714dc1eddf490f93214697617b6e06.freebuff.page/latest.json`.

Pushing to `main` also publishes the GitHub Release: `.github/workflows/release.yml`
tags the commit that carries `dist/EpicOS-<version>.apk` as `v<version>` and attaches
the APK to the release, so every shipped build shows up under Releases.

## Permissions

| Permission | Why |
| --- | --- |
| `INTERNET` | built-in web search |
| `SET_WALLPAPER` | "set image as system wallpaper" |
| `REQUEST_INSTALL_PACKAGES` | hand the automatically downloaded update to the system installer; Android asks for it once, the first time an update arrives |
| `QUERY_ALL_PACKAGES` | list every launchable app (a launcher cannot work without it on Android 11+) |

That is the whole list. There are no network calls except the update check and the
search page you request.

## Project layout

```
app/src/main/AndroidManifest.xml   launcher activity, browser activity, permissions
app/src/main/java/com/bouncerz/ui/
  MainActivity.java    home screen, drawer, search, dialogs, gestures, wallpaper
  WebActivity.java     in-app WebView browser for search
  NotesActivity.java   notepad list
  NoteEditorActivity.java  writes and deletes a single note
  NotesRepo.java       notes stored as JSON in app storage
  AppRepo.java         installed-app scan + home/dock layout resolution
  AppGridAdapter.java  drawer grid adapter
  AppEntry.java        app model
  Palette.java         resolved colours for the current accent/theme
  Theme.java           accent presets + colour math
  Prefs.java           settings and saved layout
  Ui.java              dp/rounded-drawable/ripple helpers
app/src/main/res/      layouts, vectors, strings, animations
tools/make_icons.py    generates launcher PNGs + artifacts/bouncerz-icon.png
build.sh               aapt2 + javac + d8 + zipalign + apksigner build
```

## Build

Needs a JDK 17 and Android SDK build-tools 34 + platform 34
(`sdkmanager "build-tools;34.0.0" "platforms;android-34"`). Pass `ANDROID_SDK_ROOT`
and `JAVA_HOME` if they are not at `~/android-sdk` and `~/tools/jdk`.

```bash
./build.sh
# -> dist/EpicOS-1.7.apk
```

The APK is signed with `keystore/bouncerz-release.keystore` (store/key password
`bouncerz`, alias `bouncerz`). Keep that file — Android only accepts updates signed
with the same key. For a Play Store release, generate your own key (and drop
`QUERY_ALL_PACKAGES`, which Play restricts, replacing it with launcher-role logic).

## Notes export

The notepad's **Export** button writes every note into a plain text file through the
system's own save dialog — no storage permission, and you choose the folder. On a device
with no file picker the notes go to the share sheet instead.

## Known limits

- No widgets and no unread badges. Custom per-app icons are supported, but there is no
  system-wide icon pack support.
- The app list is re-read on resume and on package install/uninstall; there is no
  background icon cache yet, so the first scan after boot can take a moment.
- The built-in browser is a plain WebView: no tabs, no bookmarks, no ad blocking.
- Weather is not included (needs a provider + API key).
