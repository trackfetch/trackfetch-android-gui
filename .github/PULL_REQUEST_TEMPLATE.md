## What changed

<!-- One or two sentences. Link the issue it fixes, e.g. "Fixes #12". -->

## Why

<!-- The problem this solves. For engine integration changes, which trackfetch bridge/contract is affected? -->

## Checklist

- [ ] Host Python wrapper tests pass (`PYTHONPATH=../trackfetch/src python3 -m unittest discover -s tests/python -v`)
- [ ] Kotlin unit tests pass (`./gradlew :app:testGithubDebugUnitTest`)
- [ ] Debug and release APKs build
- [ ] Tests added or updated for the change
- [ ] Tested on an arm64 device/emulator, or explicitly noted as not device-tested
- [ ] No signing keys, Spotify secrets, downloaded binaries or build outputs committed
- [ ] README/docs updated if user-visible behaviour or versions changed
