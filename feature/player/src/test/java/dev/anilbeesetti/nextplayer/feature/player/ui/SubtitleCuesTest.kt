package dev.anilbeesetti.nextplayer.feature.player.ui

import android.graphics.Bitmap
import androidx.media3.common.text.Cue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SubtitleCuesTest {

    @Test
    fun simultaneousDefaultCues_areStackedNewestOnTop() {
        val first = textCue("First of two cues")
        val second = textCue("Second cue")

        val result = stackDefaultPositionCues(
            listOf(
                first,
                second,
            ),
        )

        assertEquals(
            1,
            result.size,
        )
        assertEquals(
            "Second cue\nFirst of two cues",
            result.single().text.toString(),
        )
    }

    @Test
    fun singleCue_isLeftUnchanged() {
        val cues = listOf(textCue("Only line"))

        assertSame(
            cues,
            stackDefaultPositionCues(cues),
        )
    }

    @Test
    fun positionedCues_keepTheirOwnPlace() {
        val positioned = Cue.Builder()
            .setText("Top sign")
            .setLine(
                0.1f,
                Cue.LINE_TYPE_FRACTION,
            )
            .build()
        val dialogueA = textCue("Line A")
        val dialogueB = textCue("Line B")

        val result = stackDefaultPositionCues(
            listOf(
                positioned,
                dialogueA,
                dialogueB,
            ),
        )

        assertEquals(
            2,
            result.size,
        )
        assertSame(
            positioned,
            result.first(),
        )
        assertEquals(
            "Line B\nLine A",
            result.last().text.toString(),
        )
    }

    @Test
    fun bitmapCues_areNotMerged() {
        val bitmap = Cue.Builder()
            .setBitmap(
                Bitmap.createBitmap(
                    4,
                    4,
                    Bitmap.Config.ARGB_8888,
                ),
            )
            .build()
        val cues = listOf(
            bitmap,
            textCue("Dialogue"),
        )

        assertSame(
            cues,
            stackDefaultPositionCues(cues),
        )
    }

    private fun textCue(text: String): Cue = Cue.Builder().setText(text).build()
}
