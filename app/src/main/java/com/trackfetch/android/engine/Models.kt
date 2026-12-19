package com.trackfetch.android.engine

import org.json.JSONObject

/** Typed view over the JSON events emitted by `trackfetch.bridge`. */
sealed interface EngineEvent {
    data class Started(val total: Int) : EngineEvent

    data class TrackStarted(
        val index: Int,
        val total: Int,
        val artist: String,
        val title: String,
    ) : EngineEvent

    data class TrackFinished(
        val index: Int,
        val total: Int,
        val artist: String,
        val title: String,
        val status: TrackStatus,
        val reason: String?,
    ) : EngineEvent

    data class Finished(
        val success: Int,
        val skipped: Int,
        val failed: Int,
        val total: Int,
        val cancelled: Boolean,
        val doneFile: String?,
        val failedFile: String?,
    ) : EngineEvent

    companion object {
        fun parse(raw: String): EngineEvent? = try {
            fromJson(JSONObject(raw))
        } catch (_: Exception) {
            null
        }

        private fun fromJson(json: JSONObject): EngineEvent? {
            when (json.optString("type")) {
                "started" -> return Started(json.optInt("total"))
                "track_started" -> return TrackStarted(
                    index = json.optInt("index"),
                    total = json.optInt("total"),
                    artist = json.optString("artist"),
                    title = json.optString("title"),
                )
                "track_finished" -> return TrackFinished(
                    index = json.optInt("index"),
                    total = json.optInt("total"),
                    artist = json.optString("artist"),
                    title = json.optString("title"),
                    status = TrackStatus.fromWire(json.optString("status")),
                    reason = json.optString("reason").takeIf { it.isNotEmpty() },
                )
                "finished" -> return Finished(
                    success = json.optInt("success"),
                    skipped = json.optInt("skipped"),
                    failed = json.optInt("failed"),
                    total = json.optInt("total"),
                    cancelled = json.optBoolean("cancelled"),
                    doneFile = json.optString("done_file").takeIf { it.isNotEmpty() && it != "null" },
                    failedFile = json.optString("failed_file").takeIf { it.isNotEmpty() && it != "null" },
                )
                else -> return null
            }
        }
    }
}

enum class TrackStatus {
    Pending,
    Running,
    Done,
    Skipped,
    Failed;

    companion object {
        fun fromWire(value: String): TrackStatus = when (value) {
            "success" -> Done
            "skipped" -> Skipped
            "failed" -> Failed
            else -> Pending
        }
    }
}

data class NativeToolInfo(
    val name: String,
    val present: Boolean,
    val path: String?,
    val version: String?,
    val error: String?,
)

data class ToolReport(
    val ffmpeg: NativeToolInfo,
    val ffprobe: NativeToolInfo,
    val deno: NativeToolInfo,
) {
    val allPresent: Boolean get() = ffmpeg.present && ffprobe.present && deno.present
}

data class YtDlpInfo(
    val version: String?,
    val modulePath: String?,
    val updated: Boolean,
    val error: String?,
)

data class EngineRunResult(
    val ok: Boolean,
    val error: String?,
    val cancelled: Boolean,
    val success: Int,
    val skipped: Int,
    val failed: Int,
    val total: Int,
)
