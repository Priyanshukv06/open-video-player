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
    fun simultaneousSrtCues_areStackedNewestOnTop() {
        val result = stackOverlappingCues(
            listOf(
                textCue("First of two cues"),
                textCue("Second cue"),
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
    fun simultaneousBottomAlignedAssCues_areStackedNewestOnTop() {
        val result = stackOverlappingCues(
            listOf(
                assCue(
                    "First line",
                    Cue.ANCHOR_TYPE_END,
                ),
                assCue(
                    "Second line",
                    Cue.ANCHOR_TYPE_END,
                ),
            ),
        )

        assertEquals(
            1,
            result.size,
        )
        assertEquals(
            "Second line\nFirst line",
            result.single().text.toString(),
        )
    }

    @Test
    fun simultaneousTopAlignedAssCues_keepTheOlderLineOnTop() {
        val result = stackOverlappingCues(
            listOf(
                assCue(
                    "Older sign",
                    Cue.ANCHOR_TYPE_START,
                ),
                assCue(
                    "Newer sign",
                    Cue.ANCHOR_TYPE_START,
                ),
            ),
        )

        assertEquals(
            "Older sign\nNewer sign",
            result.single().text.toString(),
        )
    }

    @Test
    fun singleCue_isLeftUnchanged() {
        val cues = listOf(textCue("Only line"))

        assertSame(
            cues,
            stackOverlappingCues(cues),
        )
    }

    @Test
    fun cuesInDifferentSpots_keepTheirOwnPlace() {
        val positioned = Cue.Builder()
            .setText("Top sign")
            .setLine(
                0.1f,
                Cue.LINE_TYPE_FRACTION,
            )
            .build()
        val dialogueA = textCue("Line A")
        val dialogueB = textCue("Line B")

        val result = stackOverlappingCues(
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
            stackOverlappingCues(cues),
        )
    }

    private fun textCue(text: String): Cue = Cue.Builder().setText(text).build()

    // Media3's SSA parser places every unpositioned line at a fixed fraction for its alignment.
    private fun assCue(text: String, lineAnchor: Int): Cue = Cue.Builder()
        .setText(text)
        .setLine(
            0.95f,
            Cue.LINE_TYPE_FRACTION,
        )
        .setLineAnchor(lineAnchor)
        .setPosition(0.5f)
        .setPositionAnchor(Cue.ANCHOR_TYPE_MIDDLE)
        .build()
}
