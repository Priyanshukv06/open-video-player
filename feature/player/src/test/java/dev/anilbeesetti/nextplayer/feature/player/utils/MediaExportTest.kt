package dev.anilbeesetti.nextplayer.feature.player.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaExportTest {

    @Test
    fun clipNamesShowTheTitleAndBothEnds() {
        assertEquals(
            "Holiday 00-01-05 to 01-02-03",
            clipName(
                title = "Holiday.mkv",
                startMs = 65_400,
                endMs = 3_723_000,
            ),
        )
    }

    @Test
    fun untitledClipsStillGetAName() {
        assertEquals(
            "Clip 00-00-00 to 00-00-10",
            clipName(
                title = null,
                startMs = -5,
                endMs = 10_000,
            ),
        )
    }
}
