# AGENTS.md

Instructions for coding agents working on **trackfetch-android-gui**.

## What this repository is

An Android UI client for [`trackfetch`](../trackfetch). The engine is **not**
reimplemented here: the app embeds Python with Chaquopy and calls the public
bridge in `trackfetch.bridge`.

Read these files in `../trackfetch` before changing engine integration:

- `src/trackfetch/bridge.py` — `run`, `config_schema`, `validate_config`,
  `parse_songs` and the event contract.
- `src/trackfetch/core/tools.py` and `core/dependencies.py` — how trackfetch
  finds `ffmpeg`, `ffprobe`, `deno` and `yt-dlp`.
- `docs/architecture.md` — module boundaries of the engine.

Do not modify `../trackfetch` unless an Android-specific compatibility change is
unavoidable. If it is, keep CLI behaviour byte-for-byte identical and report the
change separately.

## Current state

MVP implementation is in place:

- Embedded Python via Chaquopy (Python 3.13 — the Chaquopy repository has no
  Pillow wheel for 3.14 yet), `trackfetch` installed from the sibling checkout
  (or `-PtrackfetchWheel`) with `--no-deps`; MCP dependencies are excluded.
- `app/src/main/python/trackfetch_android.py` wraps `trackfetch.bridge`, sets
  the Android environment and runs `yt-dlp` in-process.
- `engine/`, `data/`, `job/`, `service/` and Compose `ui/` implement the MVP:
  dynamic schema settings, Keystore secrets, download run + cancellation,
  foreground `dataSync` service, MediaStore/SAF output, history/logs, yt-dlp
  runtime update with SHA-256 verification and fallback.
- `scripts/fetch_native.sh` downloads pinned, verified arm64 Android builds of
  FFmpeg 8.1.3 (`libffmpeg.so`, `libffprobe.so`) and Deno 2.9.9 + libsqlite3
  (`libdeno.so`, `libsqlite3.so`). Binaries are gitignored.
- **Device testing has not been performed** (no arm64 device/emulator
  available). See README "What has not been verified".
- `version.properties` holds `clientVersion` and `trackfetchVersion`; the APK
  version name is `x.x.x-y.y.y`. `.github/workflows/release.yml` auto-releases
  any untagged version and bumps `trackfetchVersion` when
  `trackfetch/trackfetch` dispatches `trackfetch-release` (its release workflow
  sends that dispatch when `ANDROID_DISPATCH_TOKEN` is configured there).
  `.github/workflows/ci.yml` runs PR checks.

## Hard requirements

- Kotlin + Jetpack Compose + Material 3. One Activity, MVVM/UDF.
- `minSdk 26`, current stable `compileSdk`/`targetSdk`.
- **arm64-v8a only** in release artefacts.
- Version name is `x.x.x-y.y.y`: client `x.x.x`, trackfetch `y.y.y`.
- Distribution is GitHub Releases (sideload APK) for now. Do not add in-app APK
  installation or an auto-updater. Keep a build flag for a future Play flavour.
- `ffmpeg`, `ffprobe` and `deno` are mandatory and must be bundled as Android
  arm64 (bionic) binaries. Never fake them with stubs or silently fall back.
- The only Python entry point for the UI is `app/src/main/python/trackfetch_android.py`,
  which wraps `trackfetch.bridge`. Do not parse CLI stdout.
- All Python calls happen on a background thread, one at a time.
- Settings are generated from `bridge.config_schema()`; every config key must be
  editable and validated.
- Store mutable data in app storage; save audio through MediaStore. Do not ask
  for `MANAGE_EXTERNAL_STORAGE`.
- Never commit signing keys, Spotify secrets, downloaded binaries or build
  outputs.

## Build and checks

Java 21 is expected. On this machine the default `java` has no compiler and
GraalVM EE's `jlink` fails in AGP's `JdkImageTransform` against SDK 36, so a
full Temurin 21 JDK is used:

```bash
cd ~/trackfetch-android-gui
JAVA_HOME=/path/to/temurin-21 ./gradlew :app:assembleGithubDebug
JAVA_HOME=/path/to/temurin-21 ./gradlew :app:testGithubDebugUnitTest
PYTHONPATH=../trackfetch/src python3 -m unittest discover -s tests/python -v
```

The build machine needs Python 3.13 (`chaquopyPython=python3.13`; on this
machine `uv python install 3.13` and a `python3.13` on PATH work). Run
`./scripts/fetch_native.sh` once before building an APK that must actually run.
Do not claim a device test passed unless it actually ran on an arm64 device or
emulator.

## Work order

1. Verify Chaquopy starts and imports `trackfetch_android` + `trackfetch.bridge`.
2. Add native tools, tool discovery and smoke tests on device.
3. Wire the Python bridge to Kotlin (`engine/`), then job state and cancellation.
4. Implement the foreground service and MediaStore output.
5. Build settings from the schema, then history/logs.
6. Add yt-dlp runtime update with checksum verification and fallback.
7. Only then polish UI, release workflow and docs.

Keep the UI honest: show real versions, real tool status and real errors.
