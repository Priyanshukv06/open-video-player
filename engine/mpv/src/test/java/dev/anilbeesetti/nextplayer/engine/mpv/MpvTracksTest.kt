package dev.anilbeesetti.nextplayer.engine.mpv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MpvTracksTest {

    @Test
    fun trackIdSurvivesTheSessionsIdPrefix() {
        val id = groupId(
            MPV_AUDIO,
            3,
        )

        assertEquals(
            3,
            mpvTrackId(
                id,
                MPV_AUDIO,
            ),
        )
        assertEquals(
            3,
            mpvTrackId(
                "2:$id",
                MPV_AUDIO,
            ),
        )
    }

    @Test
    fun trackIdIgnoresOtherTypesAndEngines() {
        assertNull(
            mpvTrackId(
                groupId(
                    MPV_SUB,
                    1,
                ),
                MPV_AUDIO,
            ),
        )
        assertNull(
            mpvTrackId(
                "0:1",
                MPV_AUDIO,
            ),
        )
        assertNull(
            mpvTrackId(
                "exo:audio:1",
                MPV_AUDIO,
            ),
        )
    }

    @Test
    fun everyCodecGetsAMimeTypeMedia3SortsByType() {
        assertEquals(
            "video/avc",
            mimeType(
                MPV_VIDEO,
                "h264",
            ),
        )
        assertEquals(
            "video/x-wmv2",
            mimeType(
                MPV_VIDEO,
                "wmv2",
            ),
        )
        assertEquals(
            "audio/x-wmav2",
            mimeType(
                MPV_AUDIO,
                "wmav2",
            ),
        )
        assertEquals(
            "application/x-subrip",
            mimeType(
                MPV_SUB,
                "subrip",
            ),
        )
        assertTrue(
            mimeType(
                MPV_SUB,
                "sami",
            ).startsWith("text/"),
        )
        assertTrue(
            mimeType(
                MPV_SUB,
                "microdvd",
            ).startsWith("text/"),
        )
    }
}
