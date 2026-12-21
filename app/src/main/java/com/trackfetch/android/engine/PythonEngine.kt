package com.trackfetch.android.engine

import com.chaquo.python.PyObject
import com.chaquo.python.Python
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

/**
 * Single gateway to the embedded Python runtime.
 *
 * Every call except [cancel] runs on one serial background thread, so the
 * bridge is never entered twice at the same time. [cancel] only sets a
 * `threading.Event` and is safe to call while [run] is blocking.
 */
class PythonEngine {

    private val dispatcher: CoroutineDispatcher =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "trackfetch-python").apply { isDaemon = true }
        }.asCoroutineDispatcher()

    private var initialized = false

    private fun module(): PyObject = Python.getInstance().getModule("trackfetch_android")

    private suspend fun <T> onPython(block: (PyObject) -> T): T = withContext(dispatcher) {
        block(module())
    }

    suspend fun initialize(environment: Map<String, String>): Result<Unit> = onPython { module ->
        runCatching {
            val envJson = JSONObject().apply { environment.forEach { (key, value) -> put(key, value) } }
            val response = JSONObject(module.callAttr("initialize", envJson.toString()).toString())
            if (!response.optBoolean("ok", false)) {
                error(response.optString("error", "Python initialisation failed"))
            }
            initialized = true
            Unit
        }
    }

    suspend fun schema(): Result<JSONObject> = onPython { module ->
        runCatching {
            val response = JSONObject(module.callAttr("schema_json").toString())
            if (!response.optBoolean("ok", false)) error(response.optString("error"))
            response.getJSONObject("schema")
        }
    }

    suspend fun validate(config: JSONObject): Result<JSONObject> = onPython { module ->
        runCatching {
            val response = JSONObject(module.callAttr("validate_config_json", config.toString()).toString())
            if (!response.optBoolean("ok", false)) error(response.optString("error", "Invalid configuration"))
            response.getJSONObject("config")
        }
    }

    suspend fun parseSongs(songs: List<String>): Result<List<Pair<String, String>>> = onPython { module ->
        runCatching {
            val response = JSONObject(
                module.callAttr("parse_songs_json", JSONArray(songs).toString()).toString(),
            )
            if (!response.optBoolean("ok", false)) error(response.optString("error", "Could not parse songs"))
            val parsed = response.getJSONArray("songs")
            (0 until parsed.length()).map { index ->
                val pair = parsed.getJSONArray(index)
                pair.getString(0) to pair.getString(1)
            }
        }
    }

    suspend fun run(
        config: JSONObject,
        songs: List<String>,
        onEvent: (EngineEvent) -> Unit,
    ): EngineRunResult = onPython { module ->
        val sink = EngineEventSink { raw -> EngineEvent.parse(raw)?.let(onEvent) }
        val response = JSONObject(
            module.callAttr("run_json", config.toString(), JSONArray(songs).toString(), sink).toString(),
        )
        val ok = response.optBoolean("ok", false)
        val summary = response.optJSONObject("summary")
        EngineRunResult(
            ok = ok,
            error = response.optString("error").takeIf { !ok && it.isNotEmpty() },
            cancelled = response.optBoolean("cancelled", false) || summary?.optBoolean("cancelled", false) == true,
            success = summary?.optInt("success") ?: 0,
            skipped = summary?.optInt("skipped") ?: 0,
            failed = summary?.optInt("failed") ?: 0,
            total = summary?.optInt("total") ?: songs.size,
        )
    }

    /**
     * Request cancellation of the active run. Intentionally not routed through
     * the serial executor: that executor is busy inside `bridge.run`.
     */
    fun cancelNow(): Boolean = try {
        val response = JSONObject(module().callAttr("cancel_run").toString())
        response.optBoolean("cancelled", false)
    } catch (_: Throwable) {
        false
    }

    suspend fun toolStatus(): Result<ToolReport> = onPython { module ->
        runCatching {
            val response = JSONObject(module.callAttr("tool_status_json").toString())
            if (!response.optBoolean("ok", false)) error(response.optString("error"))
            val tools = response.getJSONObject("tools")
            ToolReport(
                ffmpeg = tools.optJSONObject("ffmpeg").toTool("ffmpeg"),
                ffprobe = tools.optJSONObject("ffprobe").toTool("ffprobe"),
                deno = tools.optJSONObject("deno").toTool("deno"),
            )
        }
    }

    suspend fun ytdlpStatus(): Result<YtDlpInfo> = onPython { module ->
        runCatching {
            val response = JSONObject(module.callAttr("ytdlp_status_json").toString())
            YtDlpInfo(
                version = response.optString("version").takeIf { it.isNotEmpty() && it != "null" },
                modulePath = response.optString("module").takeIf { it.isNotEmpty() && it != "null" },
                updated = response.optString("module").contains("/engine/yt_dlp/"),
                error = response.optString("error").takeIf { !response.optBoolean("ok", false) },
            )
        }
    }

    suspend fun activateYtdlpUpdate(path: String): Result<YtDlpInfo> = onPython { module ->
        runCatching {
            val response = JSONObject(module.callAttr("activate_ytdlp_update", path).toString())
            if (!response.optBoolean("ok", false)) error(response.optString("error", "yt-dlp update rejected"))
            YtDlpInfo(
                version = response.optString("version"),
                modulePath = response.optString("module"),
                updated = true,
                error = null,
            )
        }
    }

    private fun JSONObject?.toTool(name: String): NativeToolInfo {
        if (this == null) return NativeToolInfo(name, false, null, null, "not reported")
        return NativeToolInfo(
            name = name,
            present = optBoolean("present", false) && optString("path").isNotEmpty(),
            path = optString("path").takeIf { it.isNotEmpty() && it != "null" },
            version = optString("version").takeIf { it.isNotEmpty() && it != "null" },
            error = optString("error").takeIf { it.isNotEmpty() && it != "null" },
        )
    }

    val isInitialized: Boolean get() = initialized
}

/**
 * Explicit (non-synthetic) callback class passed to Python.
 *
 * R8 must not turn this into a lambda: Chaquopy calls `accept(String)` from
 * Python on the background thread, and release builds previously lost every
 * progress event when the SAM lambda was merged/renamed.
 */
class EngineEventSink(private val onEventJson: (String) -> Unit) {
    @Suppress("unused") // Called from Python via Chaquopy.
    fun accept(eventJson: String) {
        onEventJson(eventJson)
    }
}
