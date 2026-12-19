package com.trackfetch.android.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class RunRecord(
    val id: Long,
    val startedAt: Long,
    val finishedAt: Long?,
    val total: Int,
    val success: Int,
    val skipped: Int,
    val failed: Int,
    val cancelled: Boolean,
    val error: String?,
    val log: List<String>,
    val doneFile: String?,
    val failedFile: String?,
)

/** Last runs stored as a small JSON file in app storage (no Room). */
class HistoryRepository(private val context: Context) {

    private val file: File get() = File(context.filesDir, "history.json")

    private val _runs = MutableStateFlow<List<RunRecord>>(emptyList())
    val runs: StateFlow<List<RunRecord>> = _runs

    suspend fun load() = withContext(Dispatchers.IO) {
        _runs.value = runCatching {
            if (!file.isFile) emptyList() else parse(file.readText())
        }.getOrElse { emptyList() }
    }

    suspend fun add(record: RunRecord) = withContext(Dispatchers.IO) {
        val updated = (listOf(record) + _runs.value).take(MAX_RUNS)
        _runs.value = updated
        runCatching { file.writeText(encode(updated)) }
        Unit
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        _runs.value = emptyList()
        file.delete()
    }

    private fun parse(text: String): List<RunRecord> {
        val array = JSONArray(text)
        return (0 until array.length()).map { index ->
            val json = array.getJSONObject(index)
            val log = json.optJSONArray("log")?.let { lines ->
                (0 until lines.length()).map { lines.getString(it) }
            }.orEmpty()
            RunRecord(
                id = json.optLong("id"),
                startedAt = json.optLong("startedAt"),
                finishedAt = json.optLong("finishedAt").takeIf { it > 0 },
                total = json.optInt("total"),
                success = json.optInt("success"),
                skipped = json.optInt("skipped"),
                failed = json.optInt("failed"),
                cancelled = json.optBoolean("cancelled"),
                error = json.optString("error").takeIf { it.isNotEmpty() && it != "null" },
                log = log,
                doneFile = json.optString("doneFile").takeIf { it.isNotEmpty() && it != "null" },
                failedFile = json.optString("failedFile").takeIf { it.isNotEmpty() && it != "null" },
            )
        }
    }

    private fun encode(runs: List<RunRecord>): String {
        val array = JSONArray()
        for (run in runs) {
            array.put(
                JSONObject().apply {
                    put("id", run.id)
                    put("startedAt", run.startedAt)
                    put("finishedAt", run.finishedAt ?: 0L)
                    put("total", run.total)
                    put("success", run.success)
                    put("skipped", run.skipped)
                    put("failed", run.failed)
                    put("cancelled", run.cancelled)
                    put("error", run.error)
                    put("log", JSONArray(run.log))
                    put("doneFile", run.doneFile)
                    put("failedFile", run.failedFile)
                },
            )
        }
        return array.toString()
    }

    private companion object {
        const val MAX_RUNS = 25
    }
}
