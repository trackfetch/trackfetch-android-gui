package com.trackfetch.android

import com.trackfetch.android.engine.EngineEvent
import com.trackfetch.android.engine.TrackStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineEventTest {

    @Test
    fun parsesStartedEvent() {
        val event = EngineEvent.parse("""{"type":"started","total":3}""")
        assertEquals(EngineEvent.Started(3), event)
    }

    @Test
    fun parsesTrackStartedEvent() {
        val event = EngineEvent.parse(
            """{"type":"track_started","index":2,"total":3,"artist":"A","title":"B","song":"A - B"}""",
        )
        assertEquals(EngineEvent.TrackStarted(2, 3, "A", "B"), event)
    }

    @Test
    fun parsesTrackFinishedStatuses() {
        val done = EngineEvent.parse(
            """{"type":"track_finished","index":1,"total":3,"artist":"A","title":"B","status":"success","reason":null}""",
        ) as EngineEvent.TrackFinished
        assertEquals(TrackStatus.Done, done.status)
        assertNull(done.reason)

        val failed = EngineEvent.parse(
            """{"type":"track_finished","index":1,"total":3,"artist":"A","title":"B","status":"failed","reason":"download failed"}""",
        ) as EngineEvent.TrackFinished
        assertEquals(TrackStatus.Failed, failed.status)
        assertEquals("download failed", failed.reason)

        val skipped = EngineEvent.parse(
            """{"type":"track_finished","index":1,"total":3,"artist":"A","title":"B","status":"skipped","reason":"already_done"}""",
        ) as EngineEvent.TrackFinished
        assertEquals(TrackStatus.Skipped, skipped.status)
    }

    @Test
    fun parsesFinishedEventIncludingCancellation() {
        val event = EngineEvent.parse(
            """{"type":"finished","success":1,"skipped":0,"failed":0,"total":2,"cancelled":true,"done_file":"/x/done.txt","failed_file":null}""",
        ) as EngineEvent.Finished
        assertTrue(event.cancelled)
        assertEquals(1, event.success)
        assertEquals("/x/done.txt", event.doneFile)
        assertNull(event.failedFile)
    }

    @Test
    fun ignoresUnknownOrBrokenEvents() {
        assertNull(EngineEvent.parse("""{"type":"something_new"}"""))
        assertNull(EngineEvent.parse("not json"))
    }
}
