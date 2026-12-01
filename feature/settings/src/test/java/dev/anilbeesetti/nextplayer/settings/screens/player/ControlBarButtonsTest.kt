package dev.anilbeesetti.nextplayer.settings.screens.player

import dev.anilbeesetti.nextplayer.core.model.ControlButton
import dev.anilbeesetti.nextplayer.core.model.moved
import dev.anilbeesetti.nextplayer.core.model.toggled
import org.junit.Assert.assertEquals
import org.junit.Test

class ControlBarButtonsTest {

    private val bar = listOf(
        ControlButton.LOCK,
        ControlButton.LOOP,
        ControlButton.SHUFFLE,
    )

    @Test
    fun tickingAButtonAddsItAtTheEndAndUntickingRemovesIt() {
        assertEquals(
            bar + ControlButton.SCREENSHOT,
            bar.toggled(ControlButton.SCREENSHOT),
        )
        assertEquals(
            listOf(
                ControlButton.LOCK,
                ControlButton.SHUFFLE,
            ),
            bar.toggled(ControlButton.LOOP),
        )
    }

    @Test
    fun arrowsMoveAButtonOnePlace() {
        assertEquals(
            listOf(
                ControlButton.LOOP,
                ControlButton.LOCK,
                ControlButton.SHUFFLE,
            ),
            bar.moved(
                ControlButton.LOOP,
                -1,
            ),
        )
        assertEquals(
            listOf(
                ControlButton.LOCK,
                ControlButton.SHUFFLE,
                ControlButton.LOOP,
            ),
            bar.moved(
                ControlButton.LOOP,
                1,
            ),
        )
    }

    @Test
    fun movingPastTheEndsOrMovingAHiddenButtonChangesNothing() {
        assertEquals(
            bar,
            bar.moved(
                ControlButton.LOCK,
                -1,
            ),
        )
        assertEquals(
            bar,
            bar.moved(
                ControlButton.SHUFFLE,
                1,
            ),
        )
        assertEquals(
            bar,
            bar.moved(
                ControlButton.MUTE,
                1,
            ),
        )
    }

    @Test
    fun defaultsMatchTheOriginalBar() {
        assertEquals(
            listOf(
                ControlButton.LOCK,
                ControlButton.CONTENT_SCALE,
                ControlButton.PICTURE_IN_PICTURE,
                ControlButton.BACKGROUND_PLAY,
                ControlButton.LOOP,
                ControlButton.SHUFFLE,
            ),
            ControlButton.DEFAULTS,
        )
    }
}
