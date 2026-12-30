#!/usr/bin/env bash
# Fetch the mandatory Android arm64 (bionic) tools used by trackfetch:
#   libffmpeg.so   (FFmpeg 8.1.3, NDK r27, API 24+, with libmp3lame)
#   libffprobe.so  (FFprobe 8.1.3, same build)
#   libdeno.so     (Deno 2.9.9, Termux aarch64 build, NDK r30, API 24+)
#   libsqlite3.so  (runtime dependency of Deno, Termux build)
#
# Upstream archives are pinned by URL and verified by SHA-256 before
# extraction. Patched ELF outputs are validated semantically (AArch64 Android
# bionic, RUNPATH, NEEDED libraries, 16 KB-compatible LOAD alignment) because
# different patchelf versions can produce different but equivalent bytes.
# Installed binaries live in app/src/main/jniLibs/arm64-v8a and are NOT committed.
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
DENO_MIRROR="https://mirrors.sau.edu.cn/termux/apt/termux-main/pool/main/d/deno/deno_1%3A${DENO_VERSION}_aarch64.deb"
DENO_MIRROR_ALT="https://fast-mirror.isrc.ac.cn/termux/termux-main/pool/main/d/deno/deno_1%3A${DENO_VERSION}_aarch64.deb"
DENO_SHA="85e3a79df11b1f55cfe9ddd5263818086fb0f77168bf243532e3fbd9575bd9f8"

SQLITE_URL="https://packages.termux.dev/apt/termux-main/pool/main/libs/libsqlite/libsqlite_3.55.0_aarch64.deb"
SQLITE_SHA="0c8374c392f60b43eb61437dae1b30d1a45807960a6b80f356a398b6b722ea3a"

for tool in curl ar tar xz patchelf sha256sum readelf; do
    if ! command -v "$tool" >/dev/null 2>&1; then
        echo "error: required tool '$tool' is missing" >&2
        exit 1
    fi
done

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

download() {
    local name="$1" expected="$2" output="$3" url
    shift 3
    echo "Downloading $name"
    for url in "$@"; do
        rm -f "$output"
        if curl -fsSL --retry 3 -o "$output" "$url"; then
            if echo "$expected  $output" | sha256sum -c - >/dev/null; then
                return 0
            fi
            echo "error: checksum mismatch for $name from $url" >&2
        else
            echo "warning: could not download $name from $url" >&2
        fi
    done
    rm -f "$output"
    echo "error: no verified download available for $name" >&2
    return 1
}

download "FFmpeg 8.1.3 Android ($FFMPEG_TAG)" "$FFMPEG_SHA" "$WORK/ffmpeg.tar.gz" "$FFMPEG_URL"
tar --warning=no-unknown-keyword -xzf "$WORK/ffmpeg.tar.gz" -C "$WORK" jniLibs/arm64-v8a/libffmpeg_exec.so jniLibs/arm64-v8a/libffprobe_exec.so
install -m 0755 "$WORK/jniLibs/arm64-v8a/libffmpeg_exec.so" "$DEST/libffmpeg.so"
install -m 0755 "$WORK/jniLibs/arm64-v8a/libffprobe_exec.so" "$DEST/libffprobe.so"

# Termux removes older versions from its rolling repository. Mirrors can lag
# behind the primary, so try them without relaxing the pinned checksum.
download "Deno ${DENO_VERSION} (Termux aarch64)" "$DENO_SHA" "$WORK/deno.deb" "$DENO_URL" "$DENO_MIRROR" "$DENO_MIRROR_ALT"
download "libsqlite 3.55.0 (Termux aarch64)" "$SQLITE_SHA" "$WORK/sqlite.deb" "$SQLITE_URL"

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

verify_patched_so() {
    local file="$1"
    local dynamic
    dynamic="$(readelf -d "$file")"
    if grep -Fq 'libz.so.1' <<<"$dynamic"; then
        echo "error: $file still needs Termux libz.so.1" >&2
        exit 1
    fi
    if ! grep -Fq 'Shared library: [libz.so]' <<<"$dynamic"; then
        echo "error: $file does not need system libz.so" >&2
        exit 1
    fi
    if ! grep -Fq 'Library runpath: [$ORIGIN]' <<<"$dynamic"; then
        echo "error: $file RUNPATH is not \$ORIGIN" >&2
        exit 1
    fi
    local align
    while read -r align; do
        align="${align#0x}"
        if (( 16#$align < 0x4000 )); then
            echo "error: $file has LOAD alignment 0x$align (< 16 KB)" >&2
            exit 1
        fi
    done < <(readelf -lW "$file" | awk '/LOAD/{print $NF}')
}

verify_patched_so "$DEST/libdeno.so"
verify_patched_so "$DEST/libsqlite3.so"
for file in "$DEST"/lib*.so; do
    while read -r align; do
        align="${align#0x}"
        if (( 16#$align < 0x4000 )); then
            echo "error: $file has LOAD alignment 0x$align (< 16 KB)" >&2
            exit 1
        fi
    done < <(readelf -lW "$file" | awk '/LOAD/{print $NF}')
done

sha256sum "$DEST"/lib*.so
ls -lh "$DEST"/lib*.so
echo "Native tools ready in $DEST"
