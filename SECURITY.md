# Security policy

## Supported versions

Only the [latest release](https://github.com/trackfetch/trackfetch-android-gui/releases/latest) receives fixes.

## Reporting a vulnerability

Please **don't open a public issue**. Report it privately instead:

1. Go to [Security → Report a vulnerability](https://github.com/trackfetch/trackfetch-android-gui/security/advisories/new).
2. Describe the problem, the affected app version `x.x.x-y.y.y`, the Android version/device and how to reproduce it.

You'll get a reply within 7 days. Once a fix is released, the advisory is published with credit to you, unless you'd rather stay anonymous.

## Your Spotify credentials

The app stores Spotify credentials only on the device, encrypted with an Android Keystore key. Never paste a Client ID or Client Secret into an issue or screenshot, and never commit credentials. If you leak them, rotate the secret in the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard).

## Release signing

The release keystore and passwords are stored only as GitHub Actions secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`). They must never be committed. If you believe the signing key was exposed, open a security advisory before publishing further releases so the key can be rotated.
