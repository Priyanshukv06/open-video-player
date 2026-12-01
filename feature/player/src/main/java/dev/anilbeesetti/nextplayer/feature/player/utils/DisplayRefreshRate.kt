package dev.anilbeesetti.nextplayer.feature.player.utils

import android.view.Display
import android.view.Window
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import kotlin.math.abs
import kotlin.math.roundToInt

/** The parts of a display mode that refresh-rate matching looks at. */
internal data class DisplayModeChoice(
    val id: Int,
    val width: Int,
    val height: Int,
    val refreshRate: Float,
)

/**
 * The display mode at the current resolution whose refresh rate is a whole multiple of
 * [frameRate], so a 23.976 fps film plays at 24 Hz instead of juddering at 60 Hz. Null when the
 * current mode already fits or no mode does. The closest fit wins, then the lowest rate.
 */
internal fun matchingDisplayMode(
    current: DisplayModeChoice,
    modes: List<DisplayModeChoice>,
    frameRate: Float,
): DisplayModeChoice? {
    if (frameRate <= 0f) return null
    fun mismatch(mode: DisplayModeChoice): Float {
        val ratio = mode.refreshRate / frameRate
        val multiple = ratio.roundToInt()
        return if (multiple < 1) Float.MAX_VALUE else abs(ratio - multiple) / multiple
    }
    if (mismatch(current) <= REFRESH_RATE_TOLERANCE) return null
    return modes
        .filter { it.width == current.width && it.height == current.height }
        .filter { mismatch(it) <= REFRESH_RATE_TOLERANCE }
        .minWithOrNull(
            compareBy<DisplayModeChoice>(
                { mismatch(it) },
                { it.refreshRate },
            ),
        )
}

/**
 * Asks the display for the refresh rate that suits the playing video, or for the default mode
 * when nothing with a picture plays. The choice ends with the window, so leaving the player
 * restores the usual mode.
 */
internal fun Window.matchRefreshRate(display: Display, player: Player) {
    val frameRate = player.selectedVideoFormat()?.frameRate?.takeIf {
        it !=
            Format.NO_VALUE.toFloat()
    }
    val modeId = if (frameRate == null) {
        0
    } else {
        matchingDisplayMode(
            current = display.mode.toChoice(),
            modes = display.supportedModes.map { it.toChoice() },
            frameRate = frameRate,
        )?.id ?: return
    }
    if (attributes.preferredDisplayModeId == modeId) return
    attributes = attributes.apply { preferredDisplayModeId = modeId }
}

private fun Player.selectedVideoFormat(): Format? {
    if (!isCommandAvailable(Player.COMMAND_GET_TRACKS)) return null
    return currentTracks.groups
        .filter { it.type == C.TRACK_TYPE_VIDEO && it.isSelected }
        .firstNotNullOfOrNull { group ->
            (0 until group.length).firstOrNull(group::isTrackSelected)?.let(group::getTrackFormat)
        }
}

private fun Display.Mode.toChoice() = DisplayModeChoice(
    id = modeId,
    width = physicalWidth,
    height = physicalHeight,
    refreshRate = refreshRate,
)

// 0.2%: 24 Hz suits 23.976 fps and 60 Hz suits 29.97 fps, but 60 Hz doesn't suit 25 fps.
private const val REFRESH_RATE_TOLERANCE = 0.002f
