# Architecture

```text
Compose UI (ui/) ── AppViewModel (AndroidViewModel) ── StateFlow
        │
        ├── SettingsRepository (data/) ── config.ini in filesDir
        │        └── SecretStore ── AES/GCM key in Android Keystore
        ├── HistoryRepository (data/) ── history.json in filesDir
        ├── OutputRepository (data/) ── MediaStore Music/TrackFetch or SAF tree
        │
        ├── DownloadController (job/) ── single run, state machine
        │        └── DownloadService (service/) ── foreground dataSync + notification
        │
        └── EngineGateway = PythonEngine (engine/) ── one serial background thread
                 │  JSON in / JSON events out (EventSink.accept)
                 ▼
        python/trackfetch_android.py
                 │
                 ▼
        trackfetch.bridge (embedded Python 3.13, Chaquopy)
                 │
                 ├── ffmpeg / ffprobe / deno ── filesDir/bin symlinks → nativeLibraryDir/lib*.so
                 ├── yt-dlp ── bundled wheel, optional verified update in filesDir/engine/yt_dlp
                 ├── staging directory filesDir/staging (done.txt / failed.txt)
                 └── OutputRepository imports finished audio into MediaStore / SAF
```

## Contracts

- **Python boundary.** Kotlin calls only `trackfetch_android`:
  `initialize`, `schema_json`, `validate_config_json`, `parse_songs_json`,
  `run_json`, `cancel_run`, `tool_status_json`, `ytdlp_status_json`,
  `activate_ytdlp_update`. All return `{"ok": ...}` JSON envelopes; Python
  errors never escape as crashes. CLI stdout is never parsed.
- **Settings.** The single source of truth for keys, types, defaults and
  validation is `trackfetch.bridge.config_schema()`. `SettingsRepository`
  renders every key, stores non-secrets in a `[trackfetch]` `config.ini`, and
  validates the assembled dict with `validate_config` before saving/running.
  `output` is fixed to the app's staging directory at run time.
- **Versions.** `version.properties` is the single source of truth:
  `clientVersion` (`x.x.x`) and `trackfetchVersion` (`y.y.y`); `versionName` is
  `x.x.x-y.y.y` and `versionCode` is derived from both. `BuildConfig.TRACKFETCH_VERSION`
  is exposed to Kotlin. A trackfetch release dispatches `trackfetch-release` to
  the Android release workflow, which bumps only `trackfetchVersion` and
  publishes `vX.X.X-Y.Y.Y`.
- **Threading.** All `PythonEngine` calls except `cancelNow()` are dispatched
  to a single-thread executor and never overlap. `cancelNow()` sets the
  `threading.Event` owned by the active `run_json` call and is safe while
  `bridge.run` blocks.
- **Cancellation.** `run_json` creates a fresh `threading.Event` per run and
  passes it to `bridge.run`; cancellation takes effect between songs and is
  reported as `finished.cancelled`.
- **Events.** `started`, `track_started`, `track_finished`, `finished` are
  forwarded as JSON and mapped to typed Kotlin `EngineEvent`s.
- **Native tools.** Real Android arm64 binaries live in `nativeLibraryDir` as
  `lib*.so` (fetched by `scripts/fetch_native.sh`, never committed).
  `NativeTools` creates `filesDir/bin` symlinks under their plain names and
  prepends it to `PATH`; HOME/TMP/DENO/cache variables point into app storage.
  Tools are updated only with a new APK.
- **yt-dlp.** The bundled version is the fallback. `YtDlpUpdater` downloads a
  pure-Python wheel from PyPI, verifies SHA-256, extracts only `yt_dlp/` into
  `filesDir/engine/yt_dlp`, and Python imports it first in `sys.path`. Import
  failure rolls back by deleting the copy. `BuildConfig.ALLOW_RUNTIME_CODE_UPDATE
  = false` disables downloads and activation completely. On Android, trackfetch
  subprocess calls to `yt-dlp` are executed in-process by `yt_dlp.main()` via a
  `subprocess` shim because Android 10+ forbids executing app-data files.
- **Output.** trackfetch writes audio into `filesDir/staging`; after each
  successful track `OutputRepository` copies new audio files into
  `Music/TrackFetch` through MediaStore (API 29+) or public Music +
  MediaScanner (API 26-28), or into a SAF tree, then deletes the staged copy.
  `done.txt`/`failed.txt` stay in staging.

## Packages

```
com.trackfetch.android
├── MainActivity.kt, TrackFetchApplication.kt, AppContainer.kt
├── engine/    PythonEngine, Models, NativeTools, YtDlpUpdater
├── data/      ConfigSchema, SettingsRepository, SecretStore, HistoryRepository, OutputRepository
├── job/       DownloadController
├── service/   DownloadService
└── ui/        TrackFetchApp, screens, AppViewModel, theme/
```
