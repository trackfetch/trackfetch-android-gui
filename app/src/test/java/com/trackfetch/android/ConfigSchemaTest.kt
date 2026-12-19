package com.trackfetch.android

import com.trackfetch.android.data.ConfigSchema
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigSchemaTest {

    private val sample = JSONObject(
        """
        {
          "keys": {
            "format": {"type":"enum","default":"mp3","group":"output","description":"Audio format","choices":["mp3","m4a","opus"]},
            "audio_quality": {"type":"integer","default":5,"group":"output","description":"q","minimum":0,"maximum":9},
            "delay": {"type":"number","default":1.0,"group":"behavior","description":"d","minimum":0.0},
            "lyrics_enabled": {"type":"boolean","default":true,"group":"lyrics","description":"l"},
            "provider_opt": {"type":"string_list","default":[],"group":"metadata","description":"p"},
            "spotify_client_secret": {"type":"string","default":null,"group":"credentials","description":"s","secret":true},
            "itunes_country": {"type":"string","default":"us","group":"providers","description":"c","pattern":"^[a-z]{2}$"},
            "output": {"type":"path","default":null,"group":"output","description":"o"}
          }
        }
        """.trimIndent(),
    )

    @Test
    fun parsesEveryDescriptorField() {
        val schema = ConfigSchema.fromJson(sample)
        assertEquals(8, schema.keys.size)

        val format = schema.key("format")!!
        assertEquals(listOf("mp3", "m4a", "opus"), format.choices)
        assertEquals("mp3", format.defaultText())
        assertTrue(format.isEnum)

        val quality = schema.key("audio_quality")!!
        assertEquals("5", quality.defaultText())
        assertEquals(0.0, quality.minimum!!, 0.0)
        assertEquals(9.0, quality.maximum!!, 0.0)
        assertTrue(quality.isNumber)

        val delay = schema.key("delay")!!
        assertEquals("1", delay.defaultText())
        assertTrue(delay.isNumber)

        val lyrics = schema.key("lyrics_enabled")!!
        assertTrue(lyrics.isBoolean)
        assertEquals("true", lyrics.defaultText())

        val providerOpt = schema.key("provider_opt")!!
        assertTrue(providerOpt.isList)
        assertEquals("", providerOpt.defaultText())

        val secret = schema.key("spotify_client_secret")!!
        assertTrue(secret.secret)
        assertEquals("", secret.defaultText())

        val country = schema.key("itunes_country")!!
        assertEquals("^[a-z]{2}$", country.pattern)
        assertFalse(country.secret)

        val output = schema.key("output")!!
        assertEquals("path", output.type)
        assertEquals("", output.defaultText())
    }

    @Test
    fun groupsListEveryGroupInDeterministicOrder() {
        val groups = ConfigSchema.fromJson(sample).groups
        assertEquals(
            listOf("behavior", "credentials", "lyrics", "metadata", "output", "providers"),
            groups.map { it.first },
        )
        assertTrue(groups.all { it.second.isNotEmpty() })
    }
}
