package com.trackfetch.android

import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test
    fun versionNameFollowsClientEngineContract() {
        assertTrue(
            "Expected x.x.x-y.y.y but was ${BuildConfig.VERSION_NAME}",
            Regex("""^\d+\.\d+\.\d+-\d+\.\d+\.\d+$""").matches(BuildConfig.VERSION_NAME),
        )
    }
}
