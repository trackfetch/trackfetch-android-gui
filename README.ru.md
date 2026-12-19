# trackfetch для Android

Android-приложение для движка [trackfetch](https://github.com/trackfetch/trackfetch): вставьте или импортируйте текстовый список песен и получите MP3 с тегами и обложками в музыкальной библиотеке телефона. Приложение делает тот же разработчик, что и trackfetch; движок встроен через Chaquopy, а не переписан заново.

Версия приложения имеет вид `x.x.x-y.y.y`: `x.x.x` — версия Android-клиента, `y.y.y` — версия встроенного trackfetch. Новый релиз trackfetch автоматически собирает новый APK с той же версией клиента и новой версией движка.

<p align="center">
  <a href="README.md">English</a> · <a href="README.uk.md">Українська</a> · <b>Русский</b>
</p>

## Скачать

APK лежит в [последнем релизе](https://github.com/trackfetch/trackfetch-android-gui/releases/latest). Релизы собираются автоматически: workflow проверяет версию при каждом push, а новый релиз trackfetch запускает сборку Android-приложения.

| Устройство | APK | Контрольные суммы |
| --- | --- | --- |
| Android 8.0+ (API 26), **только arm64-v8a** | `trackfetch-android-<x.x.x>-<y.y.y>.apk` | `SHA256SUMS.txt` |

Разрешите установку из файлового менеджера или браузера. Проверить файл можно командой `sha256sum -c SHA256SUMS.txt`. Приложение не устанавливает APK само и не обновляется в фоне — каждый релиз публикуется отдельным APK на странице Releases.

## Возможности

- **Список песен.** Строки `Artist - Title` вручную или импорт `.txt` через системный выбор файлов (SAF).
- **Настоящий движок.** Встроен trackfetch `2.5.0` (Python 3.13 через Chaquopy); Kotlin вызывает только публичный `trackfetch.bridge`, вывод CLI не парсится.
- **Настоящие инструменты.** `ffmpeg`, `ffprobe` и `deno` — реальные Android arm64 (bionic) бинарники в APK, плюс `libsqlite3.so` для Deno. Заглушек и тихих fallback нет.
- **Настройки из схемы.** Все ключи `trackfetch.bridge.config_schema()` автоматически отображаются, редактируются и проверяются. Секреты (Spotify и др.) шифруются ключом Android Keystore и не попадают в `config.ini` и логи.
- **Музыкальная библиотека.** Готовые треки сохраняются в `Music/TrackFetch` через MediaStore на Android 10+, в общую папку Music на Android 8–9 или в выбранную через SAF папку.
- **Возобновляемые запуски.** Статусы треков, прогресс `i/N`, `done.txt` / `failed.txt`, история запусков и логи хранятся в памяти приложения.
- **Foreground-сервис.** Загрузка идёт в `dataSync`-сервисе с уведомлением и обработкой таймаута Android 15.
- **Обновление yt-dlp.** На экране «О программе» можно скачать pure-Python wheel с PyPI, проверить SHA-256, подключить его раньше встроенной версии и откатиться при ошибке. Флаг сборки позволяет отключить обновления кода для будущей версии в Google Play.
- **Честный экран «О программе».** Реальные версии клиента и движка, версии и статус инструментов, активная версия yt-dlp и последний лог.
- **Material Expressive UI.** Крупные скруглённые карточки, анимированная навигация, выразительный экран загрузки и редактор настроек с поиском, группами и видимыми несохранёнными изменениями.

## Разрешения и приватность

- `INTERNET` и `ACCESS_NETWORK_STATE` — метаданные, обложки и загрузка аудио.
- `FOREGROUND_SERVICE` и `FOREGROUND_SERVICE_DATA_SYNC` — сервис загрузки; `POST_NOTIFICATIONS` на Android 13+.
- `WRITE_EXTERNAL_STORAGE` только на Android 8–9 (до API 28). `MANAGE_EXTERNAL_STORAGE` не запрашивается.
- Spotify-credentials необязательны и хранятся только на устройстве в зашифрованном виде.
- Ключи подписи, секреты Spotify, скачанные бинарники и результаты сборки не коммитятся.

## Сборка из исходников

Нужны JDK 21 с рабочим `jlink` (рекомендуется Temurin 21), Android SDK 36, Python 3.13 в `PATH`, утилиты `curl`, `ar`, `tar`, `xz`, `patchelf`, `readelf`, `sha256sum` и checkout trackfetch нужной версии рядом с репозиторием.

```bash
git clone https://github.com/trackfetch/trackfetch-android-gui.git
cd trackfetch-android-gui
git clone --branch v2.5.0 https://github.com/trackfetch/trackfetch.git ../trackfetch
./scripts/fetch_native.sh
JAVA_HOME=/path/to/temurin-21 ./gradlew :app:assembleGithubDebug
```

Тесты:

```bash
JAVA_HOME=/path/to/temurin-21 ./gradlew :app:testGithubDebugUnitTest
PYTHONPATH=../trackfetch/src python3 -m unittest discover -s tests/python -v
```

Release-сборка (R8, только arm64-v8a):

```bash
JAVA_HOME=/path/to/temurin-21 ./gradlew :app:assembleGithubRelease
```

Без `keystore.properties` release APK не подписан. Для локальной подписи создайте неотслеживаемый `keystore.properties` с `storeFile`, `storePassword`, `keyAlias`, `keyPassword`. В CI используются секреты `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.

`local.properties` должен содержать `sdk.dir=/path/to/android-sdk`.

## Версии и Python-пакеты

Единый источник версии — `version.properties`:

```properties
clientVersion=0.1.1
trackfetchVersion=2.5.0
```

`versionName` равен `0.1.1-2.5.0`, а `versionCode` вычисляется из обеих версий, чтобы новый релиз trackfetch корректно обновлял приложение. Для экспериментов можно переопределить `-PclientVersion=...`, `-PtrackfetchVersion=...`, `-PversionCode=...`.

trackfetch 2.5.0 объявляет `mcp` runtime-зависимостью, которая тянет pydantic, cryptography, uvicorn и другое. Приложение использует только `trackfetch.bridge`, поэтому Chaquopy ставит пакеты с `--no-deps` и явным списком реальных зависимостей движка (mutagen, Pillow, requests, urllib3, certifi, idna, charset-normalizer, spotipy, redis, Unidecode, yt-dlp). CI падает, если в APK попадёт MCP-пакет.

## Нативные инструменты

`scripts/fetch_native.sh` скачивает закреплённые архивы и проверяет их SHA-256, патчит пути Deno из Termux и проверяет каждый итоговый бинарник: AArch64 Android (bionic), не glibc и не заглушка, `RUNPATH=$ORIGIN`, нет Termux `libz.so.1`, выравнивание LOAD под 16 КБ. Сами бинарники в git не хранятся.

| Файл | Источник | Версия | Примечания |
| --- | --- | --- | --- |
| `libffmpeg.so` / `libffprobe.so` | [mzgs/FFmpegX-Android](https://github.com/mzgs/FFmpegX-Android/releases/tag/native-ffmpeg-8.1.3-r1) | FFmpeg 8.1.3, NDK r27, API 24+ | статическая сборка, GPL, есть `libmp3lame` |
| `libdeno.so` | Termux `deno_1:2.9.9_aarch64.deb` | Deno 2.9.9, NDK r30, API 24+ | `RUNPATH=$ORIGIN`, `libz` заменён на системный `libz.so` |
| `libsqlite3.so` | Termux `libsqlite_3.55.0_aarch64.deb` | 3.55.0 | runtime-зависимость Deno |

На Android 10+ нельзя запускать файлы из данных приложения, поэтому `yt-dlp` вызывается в процессе через `yt_dlp.main()`, а `ffmpeg`, `ffprobe` и `deno` запускаются как настоящие процессы через символические ссылки в `filesDir/bin`.

## Архитектура и разработка

Границы модулей и поток данных описаны в [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), правила для агентов и участников — в [AGENTS.md](AGENTS.md) и [CONTRIBUTING.md](CONTRIBUTING.md). Единственная точка входа Python для Kotlin — `app/src/main/python/trackfetch_android.py`; все вызовы Python идут последовательно в одном фоновом потоке.

## Релизы

Каждый push в `main` запускает CI и workflow [Build & Release](.github/workflows/release.yml). Если для версии из `version.properties` ещё нет релиза `v<client>-<trackfetch>`, workflow собирает подписанный arm64 APK и публикует его вместе с `SHA256SUMS.txt`.

- Когда [trackfetch](https://github.com/trackfetch/trackfetch) публикует новый `vY.Y.Y`, его workflow отправляет `repository_dispatch` `trackfetch-release` в этот репозиторий. Здесь меняется только `trackfetchVersion`, создаётся коммит `release: embed trackfetch Y.Y.Y`, собирается и публикуется `vX.X.X-Y.Y.Y`.
- Для мгновенного dispatch в `trackfetch/trackfetch` нужен секрет `ANDROID_DISPATCH_TOKEN` — токен с правом записи в этот репозиторий. Без него релиз всё равно подхватится проверкой раз в шесть часов.
- Чтобы выпустить изменение клиента, поднимите `clientVersion` в `version.properties` и сделайте push.

> [!IMPORTANT]
> Меняйте `version.properties` в коммите, который **не** трогает `.github/workflows/`. GitHub не разрешает workflow-токену создавать тег на коммите с изменениями workflow-файлов.

## Что не проверено на устройстве

**На текущем состоянии репозитория тесты на реальном arm64-устройстве или эмуляторе не запускались.** Сборка, юнит-тесты, host-тесты Python-обёртки и проверки содержимого APK проходят, но на Android-железе не проверены: запуск Chaquopy и импорт bridge, работа `ffmpeg`/`ffprobe`/`deno`/`libsqlite3.so` из `nativeLibraryDir`, реальные загрузки, MediaStore/SAF на API 26–36, foreground-сервис и таймаут Android 15, Android Keystore, обновление yt-dlp и работа R8-release сборки.

Известные ограничения: отмена останавливает загрузку после текущего трека (`bridge.run` проверяет флаг между песнями); ключ `output` управляется приложением как staging-папка, потому что ffmpeg не может писать напрямую в MediaStore/SAF.

## Лицензия

GPL-3.0-or-later, как и trackfetch. См. [LICENSE](LICENSE).

Сделано [@ByteMe6](https://github.com/ByteMe6), автором [trackfetch](https://github.com/trackfetch/trackfetch).
