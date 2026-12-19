package com.trackfetch.android.engine

import android.content.Context
import com.trackfetch.android.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Downloads a verified, pure-Python yt-dlp wheel and installs it under
 * `filesDir/engine/yt_dlp`, which is put ahead of the bundled copy in
 * `sys.path`. Any failure leaves the bundled version in charge.
 *
 * Runtime code updates are disabled completely when
 * `BuildConfig.ALLOW_RUNTIME_CODE_UPDATE` is false (future Play flavour).
 */
class YtDlpUpdater(private val context: Context) {

    sealed interface Outcome {
        data class AlreadyCurrent(val version: String) : Outcome
        data class Updated(val version: String) : Outcome
        data class Failed(val message: String) : Outcome
    }

    private val mutex = Mutex()

    val enabled: Boolean = BuildConfig.ALLOW_RUNTIME_CODE_UPDATE

    val installRoot: File get() = File(context.filesDir, "engine/yt_dlp")
    private val metadataFile: File get() = File(context.filesDir, "engine/yt_dlp_update.json")

    fun installedVersion(): String? = runCatching {
        if (metadataFile.isFile) JSONObject(metadataFile.readText()).optString("version").takeIf { it.isNotEmpty() } else null
    }.getOrNull()

    fun hasInstalledCopy(): Boolean = File(installRoot, "yt_dlp/version.py").isFile

    suspend fun update(): Outcome = mutex.withLock {
        if (!enabled) return@withLock Outcome.Failed("Runtime code updates are disabled in this build")
        withContext(Dispatchers.IO) {
            try {
                val release = fetchReleaseInfo()
                val current = installedVersion()
                if (release.version == current && hasInstalledCopy()) {
                    return@withContext Outcome.AlreadyCurrent(release.version)
                }

                val bytes = download(release.url)
                val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
                    .joinToString("") { "%02x".format(it) }
                if (!digest.equals(release.sha256, ignoreCase = true)) {
                    return@withContext Outcome.Failed("SHA-256 mismatch for yt-dlp ${release.version}")
                }

                install(bytes, release.version, digest)
                Outcome.Updated(release.version)
            } catch (t: Throwable) {
                Outcome.Failed(t.message ?: t.javaClass.simpleName)
            }
        }
    }

    private data class Release(val version: String, val url: String, val sha256: String)

    private fun fetchReleaseInfo(): Release {
        val connection = (URL(PYPI_JSON).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", userAgent())
            setRequestProperty("Accept", "application/json")
        }
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        connection.disconnect()

        val json = JSONObject(body)
        val version = json.getJSONObject("info").getString("version")
        val urls = json.getJSONArray("urls")
        for (index in 0 until urls.length()) {
            val file = urls.getJSONObject(index)
            val name = file.optString("filename")
            if (!name.endsWith("-py3-none-any.whl")) continue
            val digest = file.optJSONObject("digests")?.optString("sha256").orEmpty()
            if (digest.length != 64) error("No SHA-256 published for $name")
            return Release(version, file.getString("url"), digest)
        }
        error("No pure-Python yt-dlp wheel found on PyPI")
    }

    private fun download(url: String): ByteArray {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", userAgent())
        }
        try {
            if (connection.responseCode !in 200..299) {
                error("HTTP ${connection.responseCode} while downloading yt-dlp")
            }
            return connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }

    private fun install(bytes: ByteArray, version: String, sha256: String) {
        val staging = File(context.cacheDir, "ytdlp_stage")
        staging.deleteRecursively()
        if (!staging.mkdirs()) error("Cannot create staging directory")

        var entries = 0
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (entry.isDirectory) {
                    zip.closeEntry()
                    continue
                }
                if (!name.startsWith("yt_dlp/") || name.contains("..") || name.startsWith("/")) {
                    zip.closeEntry()
                    continue
                }
                val target = File(staging, name)
                if (!target.canonicalPath.startsWith(staging.canonicalPath + File.separator)) {
                    error("Unsafe path in yt-dlp wheel: $name")
                }
                target.parentFile?.mkdirs()
                target.outputStream().use { output -> zip.copyTo(output) }
                zip.closeEntry()
                entries++
            }
        }

        if (entries == 0 || !File(staging, "yt_dlp/version.py").isFile) {
            staging.deleteRecursively()
            error("Downloaded yt-dlp wheel is incomplete")
        }

        val target = installRoot
        target.parentFile?.mkdirs()
        if (target.exists() && !target.deleteRecursively()) {
            staging.deleteRecursively()
            error("Cannot replace the previous yt-dlp copy")
        }
        if (!staging.renameTo(target)) {
            staging.copyRecursively(target, overwrite = true)
            staging.deleteRecursively()
        }

        metadataFile.parentFile?.mkdirs()
        metadataFile.writeText(
            JSONObject().apply {
                put("version", version)
                put("sha256", sha256)
                put("installedAt", System.currentTimeMillis())
            }.toString(),
        )
    }

    fun discardInstalledCopy() {
        installRoot.deleteRecursively()
        metadataFile.delete()
    }

    private fun userAgent(): String = "trackfetch-android/${BuildConfig.VERSION_NAME}"

    private companion object {
        const val PYPI_JSON = "https://pypi.org/pypi/yt-dlp/json"
    }
}
