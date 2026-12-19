package com.trackfetch.android.engine

import android.content.Context
import java.io.File
import java.nio.file.Files

/**
 * Locates the mandatory Android arm64 tools shipped in `jniLibs/arm64-v8a` and
 * exposes them to Python under their normal names.
 *
 * Android only executes native libraries from the APK's `nativeLibraryDir`, and
 * the packaging rules require the `lib*.so` file names. trackfetch and yt-dlp
 * however look up `ffmpeg`, `ffprobe` and `deno` by name, so a directory of
 * symlinks (`filesDir/bin`) is prepended to `PATH`. Execution resolves to the
 * real ELF file inside `nativeLibraryDir`, which is executable.
 */
class NativeTools(private val context: Context) {

    private val nativeDir = File(context.applicationInfo.nativeLibraryDir)
    private val binDir = File(context.filesDir, "bin")

    val tools = listOf(
        Tool("ffmpeg", "libffmpeg.so"),
        Tool("ffprobe", "libffprobe.so"),
        Tool("deno", "libdeno.so"),
        // Runtime dependency of Deno. Also linked under binDir so a $ORIGIN
        // lookup resolves whether it starts from nativeLibraryDir or the shim.
        Tool("libsqlite3.so", "libsqlite3.so"),
    )

    data class Tool(val name: String, val library: String)

    data class ToolState(val name: String, val library: String, val available: Boolean, val size: Long)

    fun states(): List<ToolState> = tools.map { tool ->
        val library = File(nativeDir, tool.library)
        ToolState(tool.name, tool.library, library.isFile && library.length() > 0, library.length())
    }

    fun missing(): List<String> = states().filterNot { it.available }.map { it.name }

    /** Create (or refresh) the `PATH` shims and return false if that failed. */
    fun prepareShims(): Boolean {
        if (!binDir.isDirectory && !binDir.mkdirs()) return false

        var ok = true
        for (tool in tools) {
            val source = File(nativeDir, tool.library)
            val link = File(binDir, tool.name)
            if (!source.isFile) {
                ok = false
                continue
            }
            try {
                if (link.exists() || Files.isSymbolicLink(link.toPath())) {
                    Files.deleteIfExists(link.toPath())
                }
                Files.createSymbolicLink(link.toPath(), source.toPath())
            } catch (_: Throwable) {
                // Keep whatever is there; the tool status screen reports the
                // real result instead of pretending the tool works.
                ok = false
            }
        }
        return ok
    }

    fun environment(): Map<String, String> {
        val files = context.filesDir
        val cache = context.cacheDir
        val tmp = File(cache, "tmp").apply { mkdirs() }
        val deno = File(files, "deno").apply { mkdirs() }
        val fetchCache = File(files, "cache/trackfetch").apply { mkdirs() }
        val home = files

        val basePath = System.getenv("PATH") ?: "/system/bin:/system/xbin"
        val path = (listOf(binDir.absolutePath) + basePath.split(':').filter { it.isNotBlank() })
            .distinct()
            .joinToString(":")

        return linkedMapOf(
            "HOME" to home.absolutePath,
            "TMPDIR" to tmp.absolutePath,
            "TMP" to tmp.absolutePath,
            "TEMP" to tmp.absolutePath,
            "XDG_CACHE_HOME" to cache.absolutePath,
            "XDG_CONFIG_HOME" to File(files, "config").apply { mkdirs() }.absolutePath,
            "DENO_DIR" to deno.absolutePath,
            "TRACKFETCH_CACHE_DIR" to fetchCache.absolutePath,
            "PATH" to path,
            "LANG" to "en_US.UTF-8",
            "LC_ALL" to "en_US.UTF-8",
            "PYTHONUTF8" to "1",
            "PYTHONIOENCODING" to "utf-8",
        )
    }

    val shimDir: File get() = binDir
    val nativeLibraryDir: File get() = nativeDir
}
