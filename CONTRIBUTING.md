# Contributing to trackfetch for Android

Thanks for helping out. Bug reports, Android UI fixes, build improvements, docs fixes and translations are welcome.

## Reporting a bug

Most bugs are either a wrong song from the engine or an Android integration issue. Include in the [bug report](https://github.com/trackfetch/trackfetch-android-gui/issues/new?template=bug_report.yml):

- the exact `Artist - Title` line(s) from your input,
- the app version `x.x.x-y.y.y`, Android version and device model,
- whether the track failed, matched the wrong song or did not appear in your Music app,
- the relevant lines from **About → Last log**. Never include your Spotify credentials.

Engine matching bugs may also affect the CLI trackfetch project; mention the versions shown on the About screen.

## Development setup

```bash
git clone https://github.com/trackfetch/trackfetch-android-gui.git
cd trackfetch-android-gui
git clone --branch v2.5.0 https://github.com/trackfetch/trackfetch.git ../trackfetch
./scripts/fetch_native.sh
```

Requirements are listed in the README: JDK 21 (Temurin recommended), Android SDK 36, Python 3.13, plus `binutils`, `patchelf`, `curl`, `tar` and `xz`. Native binaries are gitignored and must be fetched, never committed.

## Before you open a pull request

```bash
PYTHONPATH=../trackfetch/src python3 -m unittest discover -s tests/python -v
JAVA_HOME=/path/to/temurin-21 ./gradlew :app:testGithubDebugUnitTest
JAVA_HOME=/path/to/temurin-21 ./gradlew :app:assembleGithubDebug
```

- Run `./scripts/fetch_native.sh` before building an APK you intend to run on a device.
- Keep `app/src/main/python/trackfetch_android.py` the only Python entry point for Kotlin. Extend the wrapper and its host tests instead of calling the engine differently.
- Do not parse CLI stdout, add MCP dependencies to the APK, fake native tools, or request `MANAGE_EXTERNAL_STORAGE`.
- Add or update a test for every bug fix and every new behaviour. Android tests live in `app/src/test/`; host Python wrapper tests live in `tests/python/`.
- Keep pull requests focused on one change, and describe what changed and why.
- If you change the user-visible behaviour or version, update the README and `version.properties` as needed.
- **Do not edit `.github/workflows/` in the same commit that bumps `version.properties`.** GitHub's workflow token cannot create a release tag on a commit that changes workflow files.

## Device testing

If you have an arm64 Android device or emulator, please say what you tested (install, startup, download, MediaStore/SAF output, yt-dlp update, etc.) in the pull request. If you could not test on a device, say so explicitly; CI checks the APK contents but cannot run Android code.

## License

By contributing, you agree that your contributions are licensed under the [GPL-3.0-or-later](LICENSE), the same license as trackfetch.

## Code of conduct

This project follows the [Contributor Covenant](CODE_OF_CONDUCT.md). By taking part, you agree to uphold it.
