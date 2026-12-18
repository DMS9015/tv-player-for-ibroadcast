# TV Player for iBroadcast (Unofficial)

A lightweight, native 10-foot music library player for **Amazon Fire TV** and **Android TV / Google TV**, built with Kotlin, Jetpack Compose, and AndroidX Media3 (ExoPlayer) — with **zero Google Play Services dependencies**.

> **Disclaimer:** This is an independent, unofficial third-party client powered by the [iBroadcast Developer API](https://help.ibroadcast.com/developer/introduction). It is not affiliated with or officially endorsed by iBroadcast.

---

## Features

- **Wide TV Compatibility (`minSdk = 28`):** Runs on Fire OS 7+ (Fire TV Stick 4K Max 1st & 2nd Gen), Android TV 9+, and Google TV.
- **Easy TV Sign-In (OAuth 2.0 Device Code + QR Code):** Displays a scannable QR code and short activation code (`ibroadcast.com/device`) — approve on your phone or computer with no password typing on the TV remote, and automatically revokes tokens on Sign Out.
- **Full Library Browsing:**
  - **Home Dashboard** (Quick Radio Stations, Recently Added Albums, Playlists, Top Genres, Most Played)
  - **Albums** with sorting (`Title A–Z / Z–A`, `Album Artist`, `Year`, `Recently Added`, `Most Played`, `Rating`) + fast `# A–Z` quick-jump bar
  - **Album Artists** (grouping compilations under *Various Artists*) + toggle for **All Track Artists** with sorting and `# A–Z` jump bar
  - **Genres**, **Playlists**, **Tracks**, and instant local **Search**
  - Restores exact scroll and D-pad focus position when pressing Back from Album, Artist, Genre, Playlist, or Full-Screen Now Playing views
  - Automatic library freshness sync via `status.lastmodified`
- **Server-Powered Radio:**
  - Official iBroadcast server-side **Moods** (`Happy`, `Party`, `Dance`, `Relaxed`, `Workout`, `Chill`)
  - **Track / Album / Artist Radio** via iBroadcast's server similarity `seed` engine with endless queue chaining
  - **Random Library Radio** (`random_tracks`) + **Decades** & **Genre Radios**, with one-click **Save Playlist**
- **Native Playback & Remote Controls:**
  - Background playback via Media3 `ExoPlayer` + `MediaSessionService` (stays in sync if you press Home and return to the app)
  - Full Fire TV / Android TV remote media key support (`Play/Pause`, `Next`, `Previous`, `FF`, `RW`)
  - **Up Next Queue** management (`Play Next`, `Add to Queue`, jump to track, clear queue), **Shuffle**, and **Repeat** (`Off` / `All` / `One`)
  - All 6 iBroadcast streaming bitrates (`96`, `128`, `192`, `256`, `320 kbps`, and `Original`) synced with account preferences
  - Play (>10s) and Skip history reporting back to iBroadcast
- **MilkDrop Visualizer (powered by projectM):**
  - Fullscreen hardware-scaled OpenGL ES MilkDrop 2 visualizer with over 9,600 *Cream of the Crop* presets (reads Media3 PCM audio directly — no microphone permission required)
  - **Auto (Genre)** preset matching (`Chill`, `Normal`, `Intense`) based on the current track's genre, with manual override (`Auto (Genre)`, `All Presets`, `Chill`, `Normal`, `Intense`)
  - Auto-hiding TV remote HUD (`Prev` / `Next` / `Random` preset, `Auto` / `Locked`, category picker, track controls), plus quick `D-pad ◀ / ▶` preset skipping when the HUD is hidden
  - Optional **Auto-Fade into MilkDrop** idle timer in Settings (`Off`, `15s`, `30s`, `60s`)

---

## Setup & Login (Bring Your Own Client ID)

The public release APK does **not** include a bundled OAuth Client ID. To sign in with your own iBroadcast account:

1. Open [media.ibroadcast.com](https://media.ibroadcast.com) in a browser and sign in.
2. Open the side menu → **Apps** → **Developer** (at the bottom).
3. Create a new app and set **Grant Type** to **Device Code**.
4. Copy the generated **Client ID** (no Client Secret is needed).
5. Launch **TV Player for iBroadcast** on your Fire TV / Android TV, enter your Client ID (or send it via ADB: `adb shell input text "YOUR_CLIENT_ID"`), and click **Sign in with iBroadcast**.
6. Scan the QR code on screen or visit `ibroadcast.com/device` and enter the activation code.

---

## Building From Source

### Prerequisites
- **JDK 17**
- **Android SDK** (`compileSdk 36`, `minSdk 28`)

### Steps
1. Copy `local.properties.example` to `local.properties` and set `sdk.dir` to your Android SDK path.
2. Download `projectM-TV-core.aar` (`v2.3.57`) from [ProjectM-Android Releases](https://github.com/johnneerdael/ProjectM-Android/releases/download/v2.3.57/projectM-TV-core.aar) and place it at `app/libs/projectM-TV-core.aar` (`.aar` binaries are excluded from Git).
3. Build a public release APK (with no Client ID baked in):
   ```bash
   ./gradlew assembleRelease -PPUBLIC_BUILD=true
   ```
   Or build a debug APK:
   ```bash
   ./gradlew assembleDebug -PPUBLIC_BUILD=true
   ```
4. The output APK will be at `app/build/outputs/apk/release/app-release.apk` (or `debug/app-debug.apk`).

---

## Sideloading to Fire TV / Android TV via ADB

1. Enable **ADB Debugging** in your TV's Developer Options and note the device's IP address.
2. Connect and install:
   ```bash
   adb connect <TV_IP>:5555
   adb install -r app-release.apk
   ```

---

## Credits & Third-Party Licenses

- **MilkDrop:** Originally created by **Ryan Geiss** (Nullsoft).
- **projectM & ProjectM-Android:** Real-time MilkDrop-compatible visualizer engine provided by [projectM](https://github.com/projectM-visualizer/projectm) and [ProjectM-Android](https://github.com/johnneerdael/ProjectM-Android) by John Neerdael (`projectM-TV-core.aar`, licensed under **LGPL-2.1**), bundled with the *Cream of the Crop* preset pack by the MilkDrop and projectM community preset authors.
- **iBroadcast:** Built using the official [iBroadcast Developer API](https://help.ibroadcast.com/developer/introduction).

See [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) for full details.

## License

MIT License — see [LICENSE](LICENSE). (The bundled `projectM-TV-core` library is licensed under LGPL-2.1.)
