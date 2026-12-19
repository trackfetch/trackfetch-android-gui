package com.trackfetch.android

import com.trackfetch.android.engine.EngineEvent
import com.trackfetch.android.engine.TrackStatus
import com.trackfetch.android.job.DownloadState
import com.trackfetch.android.job.JobPhase
import com.trackfetch.android.job.TrackItem
import com.trackfetch.android.job.reduce
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadProgressTest {

    private fun initialState() = DownloadState(
        phase = JobPhase.Running,
        tracks = listOf(
            TrackItem(1, "A", "One"),
            TrackItem(2, "B", "Two"),
            TrackItem(3, "C", "Three"),
        ),
        total = 3,
    )

    private fun trackStarted(index: Int, artist: String, title: String) =
        EngineEvent.TrackStarted(index, 3, artist, title)

    private fun trackFinished(
        index: Int,
        artist: String,
        title: String,
        status: TrackStatus,
    ) = EngineEvent.TrackFinished(index, 3, artist, title, status, null)

    @Test
    fun progressCountsFinishedTracksOnly() {
        var state = initialState().reduce(trackStarted(1, "A", "One"))
        assertEquals("starting a track must not count it as downloaded", 0, state.completed)
        assertEquals(TrackStatus.Running, state.tracks[0].status)

        state = state.reduce(trackFinished(1, "A", "One", TrackStatus.Done))
        assertEquals(1, state.completed)
        assertEquals(TrackStatus.Done, state.tracks[0].status)

        state = state.reduce(trackStarted(2, "B", "Two"))
        assertEquals(1, state.completed)

        state = state.reduce(trackFinished(2, "B", "Two", TrackStatus.Failed))
        assertEquals(2, state.completed)
        assertEquals(TrackStatus.Failed, state.tracks[1].status)

        state = state.reduce(trackStarted(3, "C", "Three"))
        assertEquals("last track must not show 100% while still running", 2, state.completed)
        assertEquals(TrackStatus.Running, state.tracks[2].status)

        state = state.reduce(trackFinished(3, "C", "Three", TrackStatus.Skipped))
        assertEquals(3, state.completed)
        assertEquals(TrackStatus.Skipped, state.tracks[2].status)
    }

    @Test
    fun cancelledRunKeepsPartialProgress() {
        var state = initialState().reduce(trackStarted(1, "A", "One"))
        state = state.reduce(trackFinished(1, "A", "One", TrackStatus.Done))
        state = state.reduce(
            EngineEvent.Finished(
                success = 1,
                skipped = 0,
                failed = 0,
                total = 3,
                cancelled = true,
                doneFile = null,
                failedFile = null,
            ),
        )
        assertEquals(1, state.completed)
        assertEquals(3, state.total)
        assertTrue(state.summary?.cancelled == true)
    }

    @Test
    fun startedEventSetsTotalWithoutResettingProgress() {
        val state = initialState().copy(completed = 1).reduce(EngineEvent.Started(3))
        assertEquals(JobPhase.Running, state.phase)
        assertEquals(1, state.completed)
        assertEquals(3, state.total)
    }
}
