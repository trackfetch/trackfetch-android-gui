<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/hero-dark.svg">
  <img src=".github/assets/hero-light.svg" alt="trackfetch — Твоя музыка. Твои файлы. Твоя библиотека." width="100%">
</picture>

# trackfetch для Android

**Твоя музыка. Твои файлы. Твоя библиотека.**

Превратите список песен в аудиофайлы с тегами на Android. Вставьте или импортируйте текстовый список, выберите папку и следите за загрузкой каждого трека.

**[Скачать APK](https://github.com/trackfetch/trackfetch-android-gui/releases/latest)** · [CLI для компьютера](https://github.com/trackfetch/trackfetch/blob/master/README.ru.md) · [Быстрый старт](#быстрый-старт) · [Скриншоты](#скриншоты)

Android 8.0+ · только arm64-v8a · Проверка на реальном устройстве ещё предстоит.

[English](README.md) · [Українська](README.uk.md) · [Русский](README.ru.md)

## Скриншоты

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset=".github/assets/screenshots/songs-dark.png"><img alt="Экран песен со списком и итогом запуска" src=".github/assets/screenshots/songs-light.png" width="23%"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset=".github/assets/screenshots/queue-dark.png"><img alt="Очередь треков со статусами" src=".github/assets/screenshots/queue-light.png" width="23%"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset=".github/assets/screenshots/settings-dark.png"><img alt="Настройки с поиском, сгенерированные из схемы trackfetch" src=".github/assets/screenshots/settings-light.png" width="23%"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset=".github/assets/screenshots/history-dark.png"><img alt="История запусков с итогами и логами" src=".github/assets/screenshots/history-light.png" width="23%"></picture>
</p>

## Скачать

APK лежит в [последнем релизе](https://github.com/trackfetch/trackfetch-android-gui/releases/latest). Релизы собираются автоматически: workflow проверяет версию при каждом push, а новый релиз trackfetch запускает сборку Android-приложения.

| Устройство | APK | Контрольные суммы |
| --- | --- | --- |
| Android 8.0+ (API 26), **только arm64-v8a** | `trackfetch-android-<x.x.x>-<y.y.y>.apk` | `SHA256SUMS.txt` |

Разрешите установку из файлового менеджера или браузера. Проверить файл можно командой `sha256sum -c SHA256SUMS.txt`. Приложение не устанавливает APK само и не обновляется в фоне — каждый релиз публикуется отдельным APK на странице Releases.

## Быстрый старт

1. Установите APK arm64-v8a из [последнего релиза](https://github.com/trackfetch/trackfetch-android-gui/releases/latest) и откройте trackfetch.
2. Вставьте по одной строке `Artist - Title` или импортируйте `.txt` через системный выбор файлов Android.
3. При желании выберите свою папку; иначе готовые треки попадут в `Music/TrackFetch` в музыкальной библиотеке.
4. Нажмите **Download songs**. Прогресс, результаты по трекам и логи появятся на вкладке Songs.
5. Откройте **About**, чтобы увидеть реальные версии, статус инструментов, обновить yt-dlp или скопировать последний лог.

## Возможности

- **Список песен.** Строки `Artist - Title` вручную или импорт `.txt` через системный выбор файлов (SAF).
- **Настоящий движок.** Встроен trackfetch `2.5.0` (Python 3.13 через Chaquopy); Kotlin вызывает только публичный `trackfetch.bridge`, вывод CLI не парсится.
- **Настоящие инструменты.** `ffmpeg`, `ffprobe` и `deno` — реальные Android arm64 (bionic) бинарники в APK, плюс `libsqlite3.so` для Deno. Заглушек и тихих fallback нет.
- **Настройки из схемы.** Все ключи `trackfetch.bridge.config_schema()` автоматически отображаются, редактируются и проверяются. Секреты (Spotify и др.) шифруются ключом Android Keystore и не попадают в `config.ini` и логи.
- **Музыкальная библиотека.** Готовые треки сохраняются в `Music/TrackFetch` через MediaStore на Android 10+, в общую папку Music на Android 8–9 или в выбранную через SAF папку.
- **Возобновляемые запуски.** Статусы треков, прогресс `i/N`, `done.txt` / `failed.txt`, история запусков и логи хранятся в памяти приложения.
- **Тексты песен.** Ищет синхронизированные и обычные тексты на [LRCLIB](https://lrclib.net/) и встраивает их в теги MP3, M4A и Opus (или пишет `.lrc`-файл рядом в режиме sidecar). Отсутствие текста никогда не срывает загрузку, а Android-обёртка повторяет поиск без примечаний в скобках и по одному названию, если строгое совпадение не найдено.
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

## Частые вопросы

**Нужны данные Spotify?** Нет. Источник метаданных iTunes по умолчанию работает без ключа; Spotify необязателен.

**Где мои файлы?** По умолчанию в `Music/TrackFetch`; можно выбрать другую папку.

**Можно работать на компьютере?** Да. См. [CLI для компьютера](https://github.com/trackfetch/trackfetch/blob/master/README.ru.md).

<details>
<summary>Дополнительно: сборка и архитектура</summary>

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
clientVersion=0.1.8
trackfetchVersion=2.5.0
```

`versionName` равен `0.1.8-2.5.0`, а `versionCode` вычисляется из обеих версий, чтобы новый релиз trackfetch корректно обновлял приложение. Для экспериментов можно переопределить `-PclientVersion=...`, `-PtrackfetchVersion=...`, `-PversionCode=...`.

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

</details>

## Устранение неполадок

- **Тексты не находятся или кажутся неправильными.** Тексты берутся из [LRCLIB](https://lrclib.net/) и включены по умолчанию (`Settings → Lyrics → lyrics_enabled`). Если в названии есть примечание в скобках или исполнитель записан иначе, Android-обёртка повторяет поиск без примечания, а затем только по названию. Канонический формат `Artist - Title` всё равно даёт лучшее совпадение. `lyrics_type` выбирает встроенные синхронизированные тексты, отдельный `.lrc`-файл или обычные теги с синхронизированным текстом в отдельном теге формата.
- **Загрузки с YouTube перестали работать.** Откройте **About → Check yt-dlp update**. Приложение скачивает pure-Python wheel yt-dlp с PyPI, проверяет SHA-256 и оставляет встроенную копию как запасную.
- **Сохранённые файлы не видны в музыкальном плеере.** Проверьте папку назначения на вкладке Songs (`Music/TrackFetch` или выбранная через SAF папка), запустите сканирование медиа в плеере и посмотрите лог запуска на вкладке Songs.
- **Приложение сообщает об отсутствующих нативных инструментах.** Установите официальный APK arm64-v8a из Releases. Split-APK, перепакованные и не-arm64 сборки теряют встроенные `ffmpeg`, `ffprobe` и `deno`.
- **Учётные данные Spotify отклоняются.** Они необязательны. Оставьте поля пустыми, чтобы использовать iTunes, Deezer, MusicBrainz, VocaDB и резервные обложки с YouTube.

<details>
<summary>Для сопровождающих: релизы</summary>

## Релизы

Каждый push в `main` запускает CI и workflow [Build & Release](.github/workflows/release.yml). Если для версии из `version.properties` ещё нет релиза `v<client>-<trackfetch>`, workflow собирает подписанный arm64 APK и публикует его вместе с `SHA256SUMS.txt`.

- Когда [trackfetch](https://github.com/trackfetch/trackfetch) публикует новый `vY.Y.Y`, его workflow отправляет `repository_dispatch` `trackfetch-release` в этот репозиторий. Здесь меняется только `trackfetchVersion`, создаётся коммит `release: embed trackfetch Y.Y.Y`, собирается и публикуется `vX.X.X-Y.Y.Y`.
- Для мгновенного dispatch в `trackfetch/trackfetch` нужен секрет `ANDROID_DISPATCH_TOKEN` — токен с правом записи в этот репозиторий. Без него релиз всё равно подхватится проверкой раз в шесть часов.
- Чтобы выпустить изменение клиента, поднимите `clientVersion` в `version.properties` и сделайте push.

> [!IMPORTANT]
> Меняйте `version.properties` в коммите, который **не** трогает `.github/workflows/`. GitHub не разрешает workflow-токену создавать тег на коммите с изменениями workflow-файлов.

</details>

## Статус проверки

Для текущего состояния репозитория проходят автоматические проверки и smoke-тест в эмуляторе:

- host-тесты Python-обёртки, юнит-тесты Gradle, debug- и R8-минифицированная release-сборки;
- проверки содержимого APK: только arm64-v8a, встроенные инструменты на месте, нет Python-пакетов только для MCP;
- запуск Compose-интерфейса в эмуляторе x86_64 в светлой и тёмной темах, редактирование/сохранение настроек и сброс к умолчаниям, полная загрузка нескольких треков с настоящими Android-бинарниками FFmpeg/FFprobe/Deno, вывод через MediaStore и папку SAF, импорт .txt, ввод кириллицы и IME-композиция, отмена и кнопка Stop в уведомлении, History и About;
- debug- и R8-минифицированная release-сборки в этом эмуляторе (временные x86_64-бинарники).

Опубликованный release APK по-прежнему только для arm64-v8a; smoke-тест в эмуляторе использовал временные x86_64-сборки с эквивалентными Android-бинарниками. На реальном arm64-железе пока не проверено:

- что Chaquopy запускается и импортирует `trackfetch_android` и `trackfetch.bridge` в release APK;
- что встроенные `ffmpeg`, `ffprobe`, `deno` и `libsqlite3.so` работают из `nativeLibraryDir` / симлинков в `PATH` на arm64-устройствах;
- реальные загрузки с YouTube, SoundCloud, MusicBrainz и других источников на arm64-железе;
- вывод через MediaStore и SAF на API 26–36 у разных производителей;
- foreground-сервис `dataSync`, уведомление и таймаут Android 15 на реальном устройстве;
- хранение секретов в Android Keystore;
- runtime-обновление yt-dlp и откат;

Известные функциональные ограничения: отмена останавливает загрузку после текущего трека, потому что `bridge.run` проверяет флаг между песнями; ключ `output` управляется приложением как staging-папка, поскольку MediaStore/SAF нельзя писать напрямую из FFmpeg.

## Лицензия

GPL-3.0-or-later, как и trackfetch. См. [LICENSE](LICENSE).

Сделано [@ByteMe6](https://github.com/ByteMe6), автором [trackfetch](https://github.com/trackfetch/trackfetch).
