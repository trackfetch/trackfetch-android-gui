#!/usr/bin/env bash
# Fetch the mandatory Android arm64 (bionic) tools used by trackfetch:
#   libffmpeg.so   (FFmpeg 8.1.3, NDK r27, API 24+, with libmp3lame)
#   libffprobe.so  (FFprobe 8.1.3, same build)
#   libdeno.so     (Deno 2.9.9, Termux aarch64 build, NDK r30, API 24+)
#   libsqlite3.so  (runtime dependency of Deno, Termux build)
#
# All artefacts are pinned by URL and verified by SHA-256. They are installed
# into app/src/main/jniLibs/arm64-v8a and intentionally NOT committed.
#
# Requirements: curl, ar, tar, xz, patchelf, coreutils (sha256sum).
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEST="$ROOT/app/src/main/jniLibs/arm64-v8a"
mkdir -p "$DEST"

FFMPEG_TAG="native-ffmpeg-8.1.3-r1"
FFMPEG_URL="https://github.com/mzgs/FFmpegX-Android/releases/download/${FFMPEG_TAG}/ffmpeg-android.tar.gz"
FFMPEG_SHA="f4b0f5888fc196829efc6d4453a2cb18d3adb9356d0ded2215b70d788e504ad5"

DENO_VERSION="2.9.9"
DENO_URL="https://packages.termux.dev/apt/termux-main/pool/main/d/deno/deno_1%3A${DENO_VERSION}_aarch64.deb"
DENO_SHA="85e3a79df11b1f55cfe9ddd5263818086fb0f77168bf243532e3fbd9575bd9f8"

SQLITE_URL="https://packages.termux.dev/apt/termux-main/pool/main/libs/libsqlite/libsqlite_3.55.0_aarch64.deb"
SQLITE_SHA="0c8374c392f60b43eb61437dae1b30d1a45807960a6b80f356a398b6b722ea3a"

# Hashes of the final installed files (after extraction / patchelf), so a
# different toolchain or republished upstream archive cannot slip through.
OUT_FFMPEG_SHA="95ba95b7e9695ada2bd9c77e31178bf84aadf96e2add83043c7dbf0f3010b5b6"
OUT_FFPROBE_SHA="9b0abd6a1ab292971133f2a7517b8a0aa11b60964f93fcfb487e343075b6dc89"
OUT_DENO_SHA="95a94b6ac04439f6856a7fd646055f9c5ad7c46ef1cd3a7075f94739dc0c8491"
OUT_SQLITE_SHA="2993db1011f11fcbce36a1c9b589302f400df2a6f359965abe279fb1e97d34e7"

for tool in curl ar tar xz patchelf sha256sum readelf; do
    if ! command -v "$tool" >/dev/null 2>&1; then
        echo "error: required tool '$tool' is missing" >&2
        exit 1
    fi
done

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

download() {
    local name="$1" url="$2" expected="$3" output="$4"
    echo "Downloading $name"
    curl -fsSL --retry 3 -o "$output" "$url"
    echo "$expected  $output" | sha256sum -c - >/dev/null
}

download "FFmpeg 8.1.3 Android ($FFMPEG_TAG)" "$FFMPEG_URL" "$FFMPEG_SHA" "$WORK/ffmpeg.tar.gz"
tar --warning=no-unknown-keyword -xzf "$WORK/ffmpeg.tar.gz" -C "$WORK" jniLibs/arm64-v8a/libffmpeg_exec.so jniLibs/arm64-v8a/libffprobe_exec.so
install -m 0755 "$WORK/jniLibs/arm64-v8a/libffmpeg_exec.so" "$DEST/libffmpeg.so"
install -m 0755 "$WORK/jniLibs/arm64-v8a/libffprobe_exec.so" "$DEST/libffprobe.so"

download "Deno ${DENO_VERSION} (Termux aarch64)" "$DENO_URL" "$DENO_SHA" "$WORK/deno.deb"
download "libsqlite 3.55.0 (Termux aarch64)" "$SQLITE_URL" "$SQLITE_SHA" "$WORK/sqlite.deb"

mkdir -p "$WORK/deno" "$WORK/sqlite"
(cd "$WORK/deno" && ar x "$WORK/deno.deb" && tar -xf data.tar.xz)
(cd "$WORK/sqlite" && ar x "$WORK/sqlite.deb" && tar -xf data.tar.xz)

DENO_BIN="$(find "$WORK/deno" -path '*/bin/deno' -type f | head -n1)"
SQLITE_LIB="$(find "$WORK/sqlite" -name 'libsqlite3.so*' -type f | head -n1)"
if [[ -z "$DENO_BIN" || -z "$SQLITE_LIB" ]]; then
    echo "error: expected deno/libsqlite3 files missing from Termux packages" >&2
    exit 1
fi

# Termux binaries are linked against Termux's library prefix and a Termux
# libz.so.1. Point RUNPATH at the APK's nativeLibraryDir ("$ORIGIN") and use
# the platform libz.so that every Android device provides.
install -m 0755 "$DENO_BIN" "$DEST/libdeno.so"
install -m 0755 "$SQLITE_LIB" "$DEST/libsqlite3.so"
patchelf --set-rpath '$ORIGIN' --replace-needed libz.so.1 libz.so "$DEST/libdeno.so"
patchelf --set-rpath '$ORIGIN' --replace-needed libz.so.1 libz.so "$DEST/libsqlite3.so"

verify_elf() {
    local file="$1"
    if ! readelf -h "$file" | grep -q 'AArch64'; then
        echo "error: $file is not AArch64" >&2
        exit 1
    fi
    if readelf -d "$file" 2>/dev/null | grep -q 'libc\.so\.6'; then
        echo "error: $file links against glibc" >&2
        exit 1
    fi
}

verify_elf "$DEST/libffmpeg.so"
verify_elf "$DEST/libffprobe.so"
verify_elf "$DEST/libdeno.so"
verify_elf "$DEST/libsqlite3.so"

if ! readelf -l "$DEST/libdeno.so" | grep -q '/system/bin/linker64'; then
    echo "error: libdeno.so is not linked against Android's linker" >&2
    exit 1
fi

if [[ -n "$OUT_FFMPEG_SHA" ]]; then
    printf '%s  %s\n' "$OUT_FFMPEG_SHA"  "$DEST/libffmpeg.so" \
                      "$OUT_FFPROBE_SHA" "$DEST/libffprobe.so" \
                      "$OUT_DENO_SHA"    "$DEST/libdeno.so" \
                      "$OUT_SQLITE_SHA"  "$DEST/libsqlite3.so" | sha256sum -c -
fi

ls -lh "$DEST"/lib*.so
echo "Native tools ready in $DEST"
