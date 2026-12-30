<picture>
  <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/trackfetch/trackfetch-android-gui/main/.github/assets/banner-dark.svg">
  <img alt="trackfetch for Android: a text file of songs in, tagged MP3s with cover art out" src="https://raw.githubusercontent.com/trackfetch/trackfetch-android-gui/main/.github/assets/banner-light.svg" width="100%">
</picture>

**Download songs from a text list on Android.** Paste or import `Artist - Title` lines and save tagged tracks to your music library. [Download the APK](https://github.com/trackfetch/trackfetch-android-gui/releases/latest) · [Desktop CLI](https://github.com/trackfetch/trackfetch#readme)


<p align="center">
  <a href="https://github.com/trackfetch/trackfetch-android-gui/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/trackfetch/trackfetch-android-gui?style=flat-square&label=release&labelColor=15122B&color=FFB547"></a>
  <a href="https://github.com/trackfetch/trackfetch-android-gui/actions/workflows/release.yml"><img alt="Build status" src="https://img.shields.io/github/actions/workflow/status/trackfetch/trackfetch-android-gui/release.yml?branch=main&style=flat-square&label=build&labelColor=15122B"></a>
  <a href="https://github.com/trackfetch/trackfetch/releases/latest"><img alt="Embedded trackfetch" src="https://img.shields.io/badge/trackfetch-2.5.0-FFB547?style=flat-square&labelColor=15122B"></a>
  <a href="https://developer.android.com/about/versions/oreo"><img alt="Android 8.0+" src="https://img.shields.io/badge/android-8.0%2B%20%C2%B7%20arm64--v8a-FFB547?style=flat-square&labelColor=15122B"></a>
  <a href="https://github.com/trackfetch/trackfetch-android-gui/blob/main/LICENSE"><img alt="License: GPL-3.0-or-later" src="https://img.shields.io/badge/license-GPL--3.0--or--later-FFB547?style=flat-square&labelColor=15122B"></a>
</p>

<p align="center">
  <b>English</b> · <a href="README.uk.md">Українська</a> · <a href="README.ru.md">Русский</a>
</p>

<p align="center">
  <a href="#download">Download</a> ·
  <a href="#what-it-does">What it does</a> ·
  <a href="#build-from-source">Build from source</a> ·
  <a href="#native-tools">Native tools</a> ·
  <a href="#releasing">Releasing</a> ·
  <a href="#verification-status">Verification status</a>
</p>

<br>

**trackfetch for Android** puts the [trackfetch](https://github.com/trackfetch/trackfetch) engine on your phone: paste or import a text file of songs, and get tagged MP3s with cover art in your Music library. It is built by the same developer as trackfetch, with the real engine embedded through Chaquopy instead of a reimplementation.

The app version is `x.x.x-y.y.y`: the Android client is `x.x.x` and the embedded trackfetch engine is `y.y.y`. A new trackfetch release automatically produces a new APK with the same client version and the new engine version.

## Screenshots

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset=".github/assets/screenshots/songs-dark.png"><img alt="Songs screen with the set list and run summary" src=".github/assets/screenshots/songs-light.png" width="23%"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset=".github/assets/screenshots/queue-dark.png"><img alt="Track queue with per-track statuses" src=".github/assets/screenshots/queue-light.png" width="23%"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset=".github/assets/screenshots/settings-dark.png"><img alt="Searchable settings generated from the trackfetch schema" src=".github/assets/screenshots/settings-light.png" width="23%"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset=".github/assets/screenshots/history-dark.png"><img alt="Run history with totals and expandable logs" src=".github/assets/screenshots/history-light.png" width="23%"></picture>
</p>

## Download

Grab the APK from the [latest release](https://github.com/trackfetch/trackfetch-android-gui/releases/latest). Releases are automatic: the workflow checks the version on every push, and a new trackfetch release triggers a fresh Android build.

| Device | APK | Checksums |
| --- | --- | --- |
| Android 8.0+ (API 26), **arm64-v8a only** | `trackfetch-android-<x.x.x>-<y.y.y>.apk` | `SHA256SUMS.txt` |

Sideload the APK and allow installation from your file manager or browser. Verify it with `sha256sum -c SHA256SUMS.txt`. The app does not install APKs or update itself; each new release is a new APK on the Releases page.

## Quick start

1. Install the arm64-v8a APK from the [latest release](https://github.com/trackfetch/trackfetch-android-gui/releases/latest) and open trackfetch.
2. Paste one `Artist - Title` per line or import a `.txt` file with the Android file picker.
3. Optionally choose a custom output folder; otherwise finished tracks go to `Music/TrackFetch` in your music library.
4. Tap **Download songs**. Progress, per-track results and logs appear on the Songs tab.
5. Open **About** to inspect the real versions, bundled tool status, update yt-dlp or copy the latest log.

## What it does

- **Paste or import songs.** One `Artist - Title` per line, or import a `.txt` file through the Android file picker (SAF).
- **Real engine.** Embeds trackfetch `2.5.0` as Python 3.13 through Chaquopy and calls only its public bridge. The CLI is not reimplemented and its stdout is never parsed.
- **Real bundled tools.** `ffmpeg`, `ffprobe` and `deno` ship as genuine Android arm64 (bionic) binaries in the APK, plus the `libsqlite3.so` runtime dependency of Deno. There are no stubs or fake fallbacks.
- **Settings from the schema.** Every key from `trackfetch.bridge.config_schema()` is rendered, editable and validated automatically. Spotify credentials and other secrets are encrypted with the Android Keystore and never written to `config.ini` or logs.
- **Music library output.** Finished tracks go to `Music/TrackFetch` through MediaStore on Android 10+, or to the public Music collection on Android 8–9. A custom output folder can be chosen through SAF.
- **Resumable runs.** Per-track statuses, `i/N` progress, `done.txt` / `failed.txt`, run history and logs are preserved in app storage.
- **Lyrics.** Looks up synced and plain lyrics on [LRCLIB](https://lrclib.net/) and embeds them into MP3, M4A and Opus tags (or writes an `.lrc` sidecar in sidecar mode). Missing lyrics never fail a download, and the Android wrapper retries titles with trailing notes and title-only lookups when the strict match misses.
- **Foreground service.** Downloads run in a `dataSync` foreground service with a progress notification and Android 15 timeout handling.
- **yt-dlp updates.** The About screen can download a pure-Python yt-dlp wheel from PyPI, verify its SHA-256, activate it ahead of the bundled copy, and fall back silently if anything fails. A build flag can disable runtime code updates for a future Play flavour.
- **Honest About screen.** Shows real client/engine versions, real tool versions/status, the active yt-dlp version, and the last log.
- **Material Expressive UI.** Large rounded cards, animated navigation, a hero download screen and a searchable, grouped settings editor that keeps unsaved changes visible.

## Permissions and privacy

- `INTERNET` and `ACCESS_NETWORK_STATE` for metadata, cover art and audio downloads.
- `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_DATA_SYNC` for the download service, plus `POST_NOTIFICATIONS` on Android 13+.
- `WRITE_EXTERNAL_STORAGE` only on Android 8–9, capped at API 28. The app never requests `MANAGE_EXTERNAL_STORAGE`.
- Spotify credentials are optional and stored only on the device, encrypted with an Android Keystore key.
- Signing keys, Spotify secrets, downloaded tools and build outputs are never committed.

## Build from source

Requirements:

- JDK 21 with a working `jlink` (Temurin 21 is recommended).
- Android SDK with `compileSdk 36` / `platforms;android-36`, plus build-tools.
- Python 3.13 on `PATH` (`chaquopyPython=python3.13`). Chaquopy has no Pillow wheel for Python 3.14 yet.
- `curl`, `ar`, `tar`, `xz`, `patchelf`, `readelf` and `sha256sum` for fetching the native tools.
- A checkout of trackfetch at the pinned tag next to this repository, or `-PtrackfetchWheel=<url|path>`.

```bash
git clone https://github.com/trackfetch/trackfetch-android-gui.git
cd trackfetch-android-gui
git clone --branch v2.5.0 https://github.com/trackfetch/trackfetch.git ../trackfetch
./scripts/fetch_native.sh
JAVA_HOME=/path/to/temurin-21 ./gradlew :app:assembleGithubDebug
```

Unit tests and host-side Python wrapper tests:

```bash
JAVA_HOME=/path/to/temurin-21 ./gradlew :app:testGithubDebugUnitTest
PYTHONPATH=../trackfetch/src python3 -m unittest discover -s tests/python -v
```

Release build (R8/minified, arm64-v8a only):

```bash
JAVA_HOME=/path/to/temurin-21 ./gradlew :app:assembleGithubRelease
```

Without a `keystore.properties` the release APK is unsigned. Put `storeFile`, `storePassword`, `keyAlias` and `keyPassword` in an untracked `keystore.properties` in the repository root to sign locally; CI uses the `ANDROID_*` secrets described below.

Local `local.properties` must contain `sdk.dir=/path/to/android-sdk`.

## Versioning and Python packaging

`version.properties` is the single source of truth:

```properties
clientVersion=0.1.8
trackfetchVersion=2.5.0
```

The APK version name is `0.1.8-2.5.0`; the version code is derived from both versions so a new trackfetch release always upgrades cleanly. `-PclientVersion=...`, `-PtrackfetchVersion=...` and `-PversionCode=...` override it for experiments.

trackfetch 2.5.0 declares `mcp` as a runtime dependency, which would drag in pydantic, cryptography, uvicorn and more. The Android app only imports `trackfetch.bridge`, so Chaquopy installs packages with `--no-deps` and lists the real engine dependencies explicitly: mutagen, Pillow, requests, urllib3, certifi, idna, charset-normalizer, spotipy, redis, Unidecode and yt-dlp. CI fails if any MCP-only package appears inside the APK.

## Native tools

`ffmpeg`, `ffprobe` and `deno` are mandatory. `scripts/fetch_native.sh` downloads pinned upstream archives and verifies their SHA-256 checksums, patches Deno's Termux library paths, and validates every final binary: AArch64 Android (bionic), not glibc or a stub, with `$ORIGIN` RUNPATH, no Termux `libz.so.1`, and 16 KB-compatible LOAD alignment.

| File | Upstream | Version | Notes |
| --- | --- | --- | --- |
| `libffmpeg.so` / `libffprobe.so` | [mzgs/FFmpegX-Android](https://github.com/mzgs/FFmpegX-Android/releases/tag/native-ffmpeg-8.1.3-r1) | FFmpeg 8.1.3, NDK r27, API 24+ | static, GPL, includes `libmp3lame` |
| `libdeno.so` | Termux `deno_1:2.9.9_aarch64.deb` | Deno 2.9.9, NDK r30, API 24+ | `RUNPATH=$ORIGIN`, `libz` remapped to system `libz.so` |
| `libsqlite3.so` | Termux `libsqlite_3.55.0_aarch64.deb` | 3.55.0 | runtime dependency of Deno |

The binaries are gitignored and packaged as `lib*.so` with legacy extraction so Android places them in `nativeLibraryDir`, where execution is allowed. `NativeTools` creates symlinks under `filesDir/bin/{ffmpeg,ffprobe,deno}` and prepends that directory to `PATH`.

### yt-dlp on Android

Android 10+ forbids executing files from app data, so a `yt-dlp` executable cannot live in `filesDir`. `trackfetch_android.py` intercepts trackfetch subprocess calls whose command is `yt-dlp` and runs the real `yt_dlp.main(argv)` in a worker thread with a `Popen`/`run`-compatible shim. FFmpeg, FFprobe and Deno still run as real subprocesses.

## Architecture

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for module boundaries and data flow. `app/src/main/python/trackfetch_android.py` is the only Python entry point Kotlin may call; all Python calls run serially on one background thread. Settings, secrets, jobs, history and the foreground service are described there and in [AGENTS.md](AGENTS.md).

## Troubleshooting

- **Lyrics are missing or seem wrong.** Lyrics come from [LRCLIB](https://lrclib.net/) and are enabled by default (`Settings → Lyrics → lyrics_enabled`). When a title has a trailing parenthetical note or the artist spelling differs, the Android wrapper retries with the note stripped and then by track title alone. Using the canonical `Artist - Title` still gives the best match. `lyrics_type` selects inline timed lyrics, an `.lrc` sidecar, or plain tags with timed lyrics kept in the format's timed tag.
- **YouTube downloads stop working.** Open **About → Check yt-dlp update**. The app downloads a pure-Python yt-dlp wheel from PyPI, verifies its SHA-256 and keeps the bundled copy as a fallback.
- **Saved files do not appear in the music player.** Check the destination shown on the Songs tab (`Music/TrackFetch` or the SAF folder you picked), run a media scan in your player, and inspect the run log on the Songs tab.
- **The app reports missing native tools.** Install the official arm64-v8a APK from Releases. Split APKs, repacks and non-arm64 builds lose the bundled `ffmpeg`, `ffprobe` and `deno` binaries.
- **Spotify credentials are rejected.** Credentials are optional. Leave them empty to use iTunes, Deezer, MusicBrainz, VocaDB and YouTube cover fallback.

## Releasing

Every push to `main` runs CI and the [Build & Release](.github/workflows/release.yml) workflow. If `version.properties` has no matching `v<client>-<trackfetch>` release yet, the workflow builds a signed arm64 APK and publishes it with `SHA256SUMS.txt`.

Releases are wired across the two repositories:

- When [trackfetch](https://github.com/trackfetch/trackfetch) publishes a new `vY.Y.Y` release, its release workflow sends a `trackfetch-release` `repository_dispatch` to this repository. This repo bumps only `trackfetchVersion` in `version.properties`, commits it as `release: embed trackfetch Y.Y.Y`, builds and publishes `vX.X.X-Y.Y.Y`.
- The same workflow checks trackfetch's latest release every six hours as a fallback if a dispatch was missed.
- The instant dispatch needs a GitHub token with write access to this repository stored as the `ANDROID_DISPATCH_TOKEN` secret in `trackfetch/trackfetch`. Without it, the six-hourly schedule still picks up the release.

To release a client change, bump `clientVersion` (and `trackfetchVersion` if needed) in `version.properties` and push. Signing secrets live in this repository under Settings → Secrets and variables → Actions:

| Secret | Purpose |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | base64 of the release keystore |
| `ANDROID_KEYSTORE_PASSWORD` | keystore password |
| `ANDROID_KEY_ALIAS` | signing key alias |
| `ANDROID_KEY_PASSWORD` | key password |

> [!IMPORTANT]
> Bump `version.properties` in a commit that does **not** edit `.github/workflows/`. GitHub does not let the workflow token create a tag on a commit that changes workflow files.

## Verification status

Automated checks and an emulator smoke test pass for the current repository state:

- host-side Python wrapper tests, Gradle unit tests, debug and R8-minified release builds;
- APK content checks: arm64-v8a only, bundled tools present, no MCP-only Python packages;
- an x86_64 emulator run of the Compose UI in light and dark themes, settings editing/saving and defaults, a full multi-track download with real Android FFmpeg/FFprobe/Deno binaries, MediaStore and SAF folder output, .txt import, Cyrillic input and IME composition, cancellation and the notification Stop action, History and About;
- both the debug build and the R8-minified release build on that emulator (temporary x86_64 binaries).

The published release APK is still arm64-v8a only; the emulator smoke test used temporary x86_64 builds with equivalent Android binaries. The following remain unverified on real arm64 Android hardware:

- that Chaquopy starts and imports `trackfetch_android` and `trackfetch.bridge` in the release APK;
- that the bundled `ffmpeg`, `ffprobe`, `deno` and `libsqlite3.so` run from `nativeLibraryDir` / symlinked `PATH` shims on arm64 devices;
- real downloads through YouTube, SoundCloud, MusicBrainz and other sources on arm64 hardware;
- MediaStore and SAF output on API 26–36 across device vendors;
- the foreground `dataSync` service, notification and Android 15 timeout path on real hardware;
- Android Keystore secret storage;
- the yt-dlp runtime update and fallback;

Known functional limits: cancellation stops after the current track because `bridge.run` checks it between songs; the `output` key is managed by the app as a staging directory because MediaStore/SAF cannot be written by FFmpeg directly.

## Disclaimer

trackfetch for Android is for personal use with content you have the right to download. You are responsible for following copyright law where you live and the terms of service of YouTube and Spotify. It is not affiliated with or endorsed by Spotify, YouTube or TuneMyMusic. If you can, support the artists you listen to.

## Contributing

Bug reports, build fixes, UI improvements and translations are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) and the [Code of Conduct](CODE_OF_CONDUCT.md). For security issues, follow [SECURITY.md](SECURITY.md) instead of opening a public issue.

Built by [@ByteMe6](https://github.com/ByteMe6), the author of [trackfetch](https://github.com/trackfetch/trackfetch).

## License

GPL-3.0-or-later, the same as trackfetch. See [LICENSE](LICENSE).
