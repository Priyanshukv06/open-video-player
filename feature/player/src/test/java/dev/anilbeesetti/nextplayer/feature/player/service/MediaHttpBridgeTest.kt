package dev.anilbeesetti.nextplayer.feature.player.service

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaHttpBridgeTest {

    @Test
    fun rangeStartComesFromOpenAndClosedRanges() {
        assertEquals(
            1024L,
            parseRangeStart("Range: bytes=1024-"),
        )
        assertEquals(
            500L,
            parseRangeStart("range: bytes=500-999"),
        )
    }

    @Test
    fun missingOrOddRangesStartAtZero() {
        assertEquals(
            0L,
            parseRangeStart(null),
        )
        assertEquals(
            0L,
            parseRangeStart("Range: bytes=-500"),
        )
        assertEquals(
            0L,
            parseRangeStart("Range: items=1-2"),
        )
    }
}
