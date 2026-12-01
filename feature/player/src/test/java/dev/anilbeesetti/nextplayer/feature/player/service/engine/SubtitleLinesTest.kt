package dev.anilbeesetti.nextplayer.feature.player.service.engine

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import java.util.TreeSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SubtitleLinesTest {

    private val starts = TreeSet(
        listOf(
            1_000L,
            4_000L,
            9_000L,
        ),
    )

    @Test
    fun nextLineStartsAfterThePosition() {
        assertEquals(
            4_000L,
            subtitleLineTarget(
                starts,
                positionMs = 1_500,
                currentLineStartMs = 1_000,
                forward = true,
            ),
        )
    }

    @Test
    fun nextSkipsALineThePlayerLandedJustShortOf() {
        assertEquals(
            9_000L,
            subtitleLineTarget(
                starts,
                positionMs = 3_990,
                currentLineStartMs = null,
                forward = true,
            ),
        )
    }

    @Test
    fun previousIsTheLineBeforeTheOneOnScreen() {
        assertEquals(
            1_000L,
            subtitleLineTarget(
                starts,
                positionMs = 4_500,
                currentLineStartMs = 4_000,
                forward = false,
            ),
        )
    }

    @Test
    fun previousBetweenLinesRepeatsTheLineThatJustEnded() {
        assertEquals(
            4_000L,
            subtitleLineTarget(
                starts,
                positionMs = 6_000,
                currentLineStartMs = null,
                forward = false,
            ),
        )
    }

    @Test
    fun noJumpPastTheFirstOrLastLine() {
        assertNull(
            subtitleLineTarget(
                starts,
                positionMs = 9_500,
                currentLineStartMs = 9_000,
                forward = true,
            ),
        )
        assertNull(
            subtitleLineTarget(
                starts,
                positionMs = 1_200,
                currentLineStartMs = 1_000,
                forward = false,
            ),
        )
    }

    @Test
    fun readsEveryLineOfASubRipFile() {
        val srt = """
            1
            00:00:01,000 --> 00:00:02,500
            Hello

            2
            00:00:04,200 --> 00:00:06,000
            World
        """.trimIndent()

        assertEquals(
            listOf(
                1_000L,
                4_200L,
            ),
            parseLineStarts(
                srt.toByteArray(),
                MimeTypes.APPLICATION_SUBRIP,
            ),
        )
    }

    @Test
    fun unknownFormatsGiveNoLines() {
        assertEquals(
            emptyList<Long>(),
            parseLineStarts(
                ByteArray(4),
                "text/unknown",
            ),
        )
    }
}
