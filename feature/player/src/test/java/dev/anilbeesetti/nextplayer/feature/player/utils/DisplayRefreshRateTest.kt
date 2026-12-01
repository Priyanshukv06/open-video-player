package dev.anilbeesetti.nextplayer.feature.player.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisplayRefreshRateTest {

    private val hz60 = mode(
        id = 1,
        refreshRate = 60f,
    )
    private val hz24 = mode(
        id = 2,
        refreshRate = 24f,
    )
    private val hz23976 = mode(
        id = 3,
        refreshRate = 23.976f,
    )
    private val hz50 = mode(
        id = 4,
        refreshRate = 50f,
    )
    private val uhd24 = mode(
        id = 5,
        refreshRate = 24f,
        width = 3840,
        height = 2160,
    )

    @Test
    fun filmGetsTheExactRateOverTheRoundOne() {
        assertEquals(
            hz23976,
            matchingDisplayMode(
                hz60,
                listOf(
                    hz60,
                    hz24,
                    hz23976,
                    hz50,
                ),
                23.976f,
            ),
        )
    }

    @Test
    fun filmGets24HzWhenThatIsTheClosest() {
        assertEquals(
            hz24,
            matchingDisplayMode(
                hz60,
                listOf(
                    hz60,
                    hz24,
                    hz50,
                ),
                23.976f,
            ),
        )
    }

    @Test
    fun palVideoGets50Hz() {
        assertEquals(
            hz50,
            matchingDisplayMode(
                hz60,
                listOf(
                    hz60,
                    hz24,
                    hz50,
                ),
                25f,
            ),
        )
    }

    @Test
    fun aFittingModeIsKept() {
        assertNull(
            matchingDisplayMode(
                hz60,
                listOf(
                    hz60,
                    hz24,
                    hz50,
                ),
                29.97f,
            ),
        )
    }

    @Test
    fun otherResolutionsAndUnknownRatesAreLeftAlone() {
        assertNull(
            matchingDisplayMode(
                hz60,
                listOf(
                    hz60,
                    uhd24,
                ),
                24f,
            ),
        )
        assertNull(
            matchingDisplayMode(
                hz60,
                listOf(
                    hz60,
                    hz24,
                ),
                -1f,
            ),
        )
    }

    private fun mode(id: Int, refreshRate: Float, width: Int = 1920, height: Int = 1080) =
        DisplayModeChoice(
            id = id,
            width = width,
            height = height,
            refreshRate = refreshRate,
        )
}
