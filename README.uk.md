<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/banner-dark.svg">
  <img alt="trackfetch для Android: текстовий файл із піснями на вході, MP3 із тегами й обкладинками на виході" src=".github/assets/banner-light.svg" width="100%">
</picture>

<p align="center">
  <a href="https://github.com/trackfetch/trackfetch-android-gui/releases/latest"><img alt="Останній реліз" src="https://img.shields.io/github/v/release/trackfetch/trackfetch-android-gui?style=flat-square&label=release&labelColor=15122B&color=FFB547"></a>
  <a href="https://github.com/trackfetch/trackfetch-android-gui/actions/workflows/release.yml"><img alt="Статус збірки" src="https://img.shields.io/github/actions/workflow/status/trackfetch/trackfetch-android-gui/release.yml?branch=main&style=flat-square&label=build&labelColor=15122B"></a>
  <a href="https://github.com/trackfetch/trackfetch/releases/latest"><img alt="Вбудований trackfetch" src="https://img.shields.io/badge/trackfetch-2.5.0-FFB547?style=flat-square&labelColor=15122B"></a>
  <a href="https://developer.android.com/about/versions/oreo"><img alt="Android 8.0+" src="https://img.shields.io/badge/android-8.0%2B%20%C2%B7%20arm64--v8a-FFB547?style=flat-square&labelColor=15122B"></a>
  <a href="https://github.com/trackfetch/trackfetch-android-gui/blob/main/LICENSE"><img alt="Ліцензія: GPL-3.0-or-later" src="https://img.shields.io/badge/license-GPL--3.0--or--later-FFB547?style=flat-square&labelColor=15122B"></a>
</p>

<p align="center">
  <a href="README.md">English</a> · <b>Українська</b> · <a href="README.ru.md">Русский</a>
</p>

<p align="center">
  <a href="#завантаження">Завантаження</a> ·
  <a href="#що-вміє">Що вміє</a> ·
  <a href="#збірка-з-джерел">Збірка з джерел</a> ·
  <a href="#нативні-інструменти">Нативні інструменти</a> ·
  <a href="#релізи">Релізи</a> ·
  <a href="#що-не-перевірено">Що не перевірено</a>
</p>

<br>

**trackfetch для Android** переносить рушій [trackfetch](https://github.com/trackfetch/trackfetch) на телефон: вставте або імпортуйте текстовий файл із піснями й отримайте MP3 із тегами та обкладинками у своїй музичній бібліотеці. Додаток робить той самий розробник, що й trackfetch; справжній рушій вбудовано через Chaquopy, а не переписано заново.

Версія додатка має вигляд `x.x.x-y.y.y`: `x.x.x` — версія Android-клієнта, `y.y.y` — версія вбудованого рушія trackfetch. Новий реліз trackfetch автоматично створює новий APK із тією самою версією клієнта та новою версією рушія.

## Завантаження

Завантажте APK із [останнього релізу](https://github.com/trackfetch/trackfetch-android-gui/releases/latest). Релізи створюються автоматично: workflow перевіряє версію під час кожного push, а новий реліз trackfetch запускає свіжу збірку Android-додатка.

| Пристрій | APK | Контрольні суми |
| --- | --- | --- |
| Android 8.0+ (API 26), **лише arm64-v8a** | `trackfetch-android-<x.x.x>-<y.y.y>.apk` | `SHA256SUMS.txt` |

Установіть APK вручну й дозвольте встановлення з файлового менеджера або браузера. Перевірте файл командою `sha256sum -c SHA256SUMS.txt`. Додаток не встановлює APK і не оновлюється сам: кожен новий реліз — це новий APK на сторінці Releases.

## Що вміє

- **Вставка або імпорт пісень.** По одному рядку `Artist - Title` або імпорт файлу `.txt` через системний вибір файлів Android (SAF).
- **Справжній рушій.** Вбудовано trackfetch `2.5.0` як Python 3.13 через Chaquopy; викликається лише його публічний bridge. CLI не переписано, його stdout ніколи не парситься.
- **Справжні вбудовані інструменти.** `ffmpeg`, `ffprobe` і `deno` постачаються як справжні Android arm64 (bionic) бінарники в APK, разом із `libsqlite3.so` — runtime-залежністю Deno. Жодних заглушок чи фіктивних fallback-ів.
- **Налаштування зі схеми.** Кожен ключ із `trackfetch.bridge.config_schema()` автоматично відображається, редагується та перевіряється. Облікові дані Spotify та інші секрети шифруються Android Keystore і ніколи не записуються до `config.ini` чи логів.
- **Вивід у музичну бібліотеку.** Готові треки потрапляють до `Music/TrackFetch` через MediaStore на Android 10+ або до публічної колекції Music на Android 8–9. Власну папку можна вибрати через SAF.
- **Перервані запуски.** Статуси треків, прогрес `i/N`, `done.txt` / `failed.txt`, історія запусків і логи зберігаються у сховищі додатка.
- **Foreground-сервіс.** Завантаження виконуються в `dataSync` foreground-сервісі зі сповіщенням про прогрес і обробкою таймауту Android 15.
- **Оновлення yt-dlp.** На екрані «Про додаток» можна завантажити pure-Python wheel yt-dlp із PyPI, перевірити його SHA-256, активувати перед вбудованою копією та тихо відкотитися, якщо щось не вдалося. Прапорець збірки може вимкнути оновлення коду для майбутнього варіанта в Google Play.
- **Чесний екран «Про додаток».** Показує справжні версії клієнта й рушія, справжні версії та статус інструментів, активну версію yt-dlp і останній лог.
- **Material Expressive UI.** Великі скруглені картки, анімована навігація, виразний екран завантаження та редактор налаштувань із пошуком, групами й видимими незбереженими змінами.

## Дозволи та приватність

- `INTERNET` і `ACCESS_NETWORK_STATE` — метадані, обкладинки та завантаження аудіо.
- `FOREGROUND_SERVICE` і `FOREGROUND_SERVICE_DATA_SYNC` — сервіс завантаження, а також `POST_NOTIFICATIONS` на Android 13+.
- `WRITE_EXTERNAL_STORAGE` лише на Android 8–9, до API 28. Додаток ніколи не запитує `MANAGE_EXTERNAL_STORAGE`.
- Облікові дані Spotify необов'язкові й зберігаються лише на пристрої, зашифровані ключем Android Keystore.
- Ключі підпису, секрети Spotify, завантажені інструменти та результати збірки ніколи не комітяться.

## Збірка з джерел

Вимоги:

- JDK 21 із робочим `jlink` (рекомендовано Temurin 21).
- Android SDK із `compileSdk 36` / `platforms;android-36` і build-tools.
- Python 3.13 у `PATH` (`chaquopyPython=python3.13`). Chaquopy ще не має wheel Pillow для Python 3.14.
- `curl`, `ar`, `tar`, `xz`, `patchelf`, `readelf` і `sha256sum` для завантаження нативних інструментів.
- Копія trackfetch на закріпленому тезі поруч із цим репозиторієм або `-PtrackfetchWheel=<url|path>`.

```bash
git clone https://github.com/trackfetch/trackfetch-android-gui.git
cd trackfetch-android-gui
git clone --branch v2.5.0 https://github.com/trackfetch/trackfetch.git ../trackfetch
./scripts/fetch_native.sh
JAVA_HOME=/path/to/temurin-21 ./gradlew :app:assembleGithubDebug
```

Юніт-тести та host-тести Python-обгортки:

```bash
JAVA_HOME=/path/to/temurin-21 ./gradlew :app:testGithubDebugUnitTest
PYTHONPATH=../trackfetch/src python3 -m unittest discover -s tests/python -v
```

Release-збірка (R8/мініфікована, лише arm64-v8a):

```bash
JAVA_HOME=/path/to/temurin-21 ./gradlew :app:assembleGithubRelease
```

Без `keystore.properties` release APK не підписаний. Для локального підпису додайте `storeFile`, `storePassword`, `keyAlias` і `keyPassword` до невідстежуваного `keystore.properties` у корені репозиторію; CI використовує секрети `ANDROID_*`, описані нижче.

Локальний `local.properties` має містити `sdk.dir=/path/to/android-sdk`.

## Версіонування та пакування Python

`version.properties` — єдине джерело істини:

```properties
clientVersion=0.1.0
trackfetchVersion=2.5.0
```

Версія APK — `0.1.0-2.5.0`; version code обчислюється з обох версій, тому новий реліз trackfetch завжди коректно оновлюється. Для експериментів їх можна перевизначити через `-PclientVersion=...`, `-PtrackfetchVersion=...` і `-PversionCode=...`.

trackfetch 2.5.0 оголошує `mcp` runtime-залежністю, яка потягла б за собою pydantic, cryptography, uvicorn та інше. Android-додаток імпортує лише `trackfetch.bridge`, тому Chaquopy встановлює пакети з `--no-deps` і явно перелічує справжні залежності рушія: mutagen, Pillow, requests, urllib3, certifi, idna, charset-normalizer, spotipy, redis, Unidecode та yt-dlp. CI падає, якщо до APK потрапляє будь-який пакет, потрібний лише MCP.

## Нативні інструменти

`ffmpeg`, `ffprobe` і `deno` обов'язкові. `scripts/fetch_native.sh` завантажує закріплені архіви upstream і перевіряє їхні SHA-256, патчить шляхи бібліотек Deno з Termux і перевіряє кожен фінальний бінарник: AArch64 Android (bionic), не glibc і не заглушка, з `$ORIGIN` RUNPATH, без Termux `libz.so.1` і з вирівнюванням LOAD під 16 КБ.

| Файл | Джерело | Версія | Примітки |
| --- | --- | --- | --- |
| `libffmpeg.so` / `libffprobe.so` | [mzgs/FFmpegX-Android](https://github.com/mzgs/FFmpegX-Android/releases/tag/native-ffmpeg-8.1.3-r1) | FFmpeg 8.1.3, NDK r27, API 24+ | статична, GPL, містить `libmp3lame` |
| `libdeno.so` | Termux `deno_1:2.9.9_aarch64.deb` | Deno 2.9.9, NDK r30, API 24+ | `RUNPATH=$ORIGIN`, `libz` перенаправлено на системний `libz.so` |
| `libsqlite3.so` | Termux `libsqlite_3.55.0_aarch64.deb` | 3.55.0 | runtime-залежність Deno |

Бінарники ігноруються git і пакуються як `lib*.so` з legacy extraction, щоб Android розмістив їх у `nativeLibraryDir`, де дозволено виконання. `NativeTools` створює символічні посилання в `filesDir/bin/{ffmpeg,ffprobe,deno}` і додає цю теку на початок `PATH`.

### yt-dlp на Android

Android 10+ забороняє виконувати файли з даних додатка, тому виконуваний `yt-dlp` не може жити в `filesDir`. `trackfetch_android.py` перехоплює виклики subprocess у trackfetch, чия команда — `yt-dlp`, і запускає справжній `yt_dlp.main(argv)` у робочому потоці через сумісну з `Popen`/`run` обгортку. FFmpeg, FFprobe і Deno й надалі працюють як справжні підпроцеси.

## Архітектура

Межі модулів і потік даних див. у [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). `app/src/main/python/trackfetch_android.py` — єдина точка входу Python, яку може викликати Kotlin; усі виклики Python виконуються послідовно в одному фоновому потоці. Налаштування, секрети, завдання, історія та foreground-сервіс описані там, а також у [AGENTS.md](AGENTS.md).

## Релізи

Кожен push до `main` запускає CI і workflow [Build & Release](.github/workflows/release.yml). Якщо для версії з `version.properties` ще немає релізу `v<client>-<trackfetch>`, workflow збирає підписаний arm64 APK і публікує його разом із `SHA256SUMS.txt`.

Релізи зв'язані між двома репозиторіями:

- Коли [trackfetch](https://github.com/trackfetch/trackfetch) публікує новий реліз `vY.Y.Y`, його release workflow надсилає `repository_dispatch` типу `trackfetch-release` до цього репозиторію. Тут оновлюється лише `trackfetchVersion` у `version.properties`, створюється коміт `release: embed trackfetch Y.Y.Y`, збирається й публікується `vX.X.X-Y.Y.Y`.
- Той самий workflow кожні шість годин перевіряє останній реліз trackfetch як запасний варіант, якщо dispatch пропущено.
- Для миттєвого dispatch потрібен GitHub-токен із правом запису до цього репозиторію, збережений як секрет `ANDROID_DISPATCH_TOKEN` у `trackfetch/trackfetch`. Без нього реліз усе одно підхопиться протягом шести годин.

Щоб випустити зміну клієнта, підніміть `clientVersion` (і `trackfetchVersion`, якщо потрібно) у `version.properties` та зробіть push. Секрети підпису живуть у цьому репозиторії в Settings → Secrets and variables → Actions:

| Секрет | Призначення |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | base64 release-keystore |
| `ANDROID_KEYSTORE_PASSWORD` | пароль keystore |
| `ANDROID_KEY_ALIAS` | alias ключа підпису |
| `ANDROID_KEY_PASSWORD` | пароль ключа |

> [!IMPORTANT]
> Змінюйте `version.properties` у коміті, який **не** редагує `.github/workflows/`. GitHub не дозволяє токену workflow створювати тег на коміті зі змінами workflow-файлів.

## Що не перевірено

**Для поточного стану репозиторію тести на arm64-пристрої чи емуляторі не запускалися.** Збірка, юніт-тести, host-тести Python-обгортки та перевірки вмісту APK проходять, але на справжньому Android-обладнанні не перевірено:

- чи запускається Chaquopy і чи імпортуються `trackfetch_android` та `trackfetch.bridge` в APK;
- чи працюють вбудовані `ffmpeg`, `ffprobe`, `deno` та `libsqlite3.so` із `nativeLibraryDir` / символічних обгорток у `PATH`;
- справжні завантаження через YouTube, SoundCloud, MusicBrainz та інші джерела;
- вивід через MediaStore і SAF на API 26–36;
- foreground-сервіс `dataSync`, сповіщення та шлях таймауту Android 15;
- зберігання секретів в Android Keystore;
- runtime-оновлення yt-dlp і відкат;
- R8-мініфікована release-збірка під час роботи.

Відомі функціональні обмеження: скасування зупиняє завантаження після поточного треку, бо `bridge.run` перевіряє його між піснями; ключем `output` керує додаток як staging-текою, оскільки MediaStore/SAF не можна писати напряму з FFmpeg.

## Відмова від відповідальності

trackfetch для Android призначений для особистого використання з контентом, на завантаження якого ви маєте право. Ви відповідаєте за дотримання законів про авторське право у своїй країні та умов надання послуг YouTube і Spotify. Додаток не пов'язаний із Spotify, YouTube чи TuneMyMusic і не схвалений ними. Якщо можете — підтримуйте артистів, яких слухаєте.

## Участь

Повідомлення про помилки, виправлення збірки, покращення UI та переклади вітаються. Див. [CONTRIBUTING.md](CONTRIBUTING.md) і [Code of Conduct](CODE_OF_CONDUCT.md). З питань безпеки дотримуйтесь [SECURITY.md](SECURITY.md) замість створення публічного issue.

Створено [@ByteMe6](https://github.com/ByteMe6), автором [trackfetch](https://github.com/trackfetch/trackfetch).

## Ліцензія

GPL-3.0-or-later, як і trackfetch. Див. [LICENSE](LICENSE).
