package com.trackfetch.android.job

import com.trackfetch.android.engine.EngineEvent
import com.trackfetch.android.engine.EngineRunResult
import com.trackfetch.android.engine.TrackStatus
import kotlin.math.max
import kotlin.math.min

/**
 * Applies one engine event to the run state.
 *
 * `completed` counts finished tracks, not the track that just started, so the
 * UI and notification progress never run one track ahead or reach 100% while
 * the last track is still downloading.
 */
internal fun DownloadState.reduce(event: EngineEvent): DownloadState = when (event) {
    is EngineEvent.Started -> copy(
        phase = JobPhase.Running,
        total = event.total,
        completed = completed.coerceAtMost(event.total),
        log = (log + "Started: ${event.total} song(s)").takeLast(300),
    )

    is EngineEvent.TrackStarted -> copy(
        total = event.total,
        completed = completed.coerceAtMost(event.total),
        tracks = updateTrack(event.index) { it.copy(status = TrackStatus.Running, reason = null) },
    )

    is EngineEvent.TrackFinished -> copy(
        total = event.total,
        completed = max(completed, event.index).coerceAtMost(event.total),
        tracks = updateTrack(event.index) {
            it.copy(status = event.status, reason = event.reason)
        },
        log = (log + buildString {
            append("[${event.index}/${event.total}] ")
            append(event.artist).append(" - ").append(event.title).append(": ")
            append(event.status.name.lowercase())
            if (!event.reason.isNullOrBlank()) append(" (").append(event.reason).append(')')
        }).takeLast(300),
    )

    is EngineEvent.Finished -> copy(
        total = event.total,
        completed = min(completed, event.total),
        summary = EngineRunResult(
            ok = true,
            error = null,
            cancelled = event.cancelled,
            success = event.success,
            skipped = event.skipped,
            failed = event.failed,
            total = event.total,
        ),
        log = (log + buildString {
            append("Finished: ")
            append(event.success).append(" ok, ")
            append(event.skipped).append(" skipped, ")
            append(event.failed).append(" failed")
            if (event.cancelled) append(" (cancelled)")
        }).takeLast(300),
    )
}

private fun DownloadState.updateTrack(index: Int, transform: (TrackItem) -> TrackItem): List<TrackItem> =
    tracks.map { if (it.index == index) transform(it) else it }
