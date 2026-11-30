package dev.anilbeesetti.nextplayer.feature.player.ui

import android.text.SpannableStringBuilder
import androidx.media3.common.text.Cue

/**
 * Media3 paints every text cue without an explicit position at the same bottom spot, so two cues
 * shown at once (common in SRT files) are drawn on top of each other. This merges those cues into
 * one, with the newest line on top, so they stack the way VLC and mpv show them.
 */
internal fun stackDefaultPositionCues(cues: List<Cue>): List<Cue> {
    val stacked = cues.filter { it.hasDefaultPosition() }
    if (stacked.size < 2) return cues
    val text = SpannableStringBuilder()
    stacked.asReversed().forEachIndexed { index, cue ->
        if (index > 0) text.append('\n')
        text.append(cue.text)
    }
    val merged = stacked.first().buildUpon().setText(text).build()
    return cues.filterNot { it.hasDefaultPosition() } + merged
}

private fun Cue.hasDefaultPosition(): Boolean = bitmap == null &&
    text != null &&
    line == Cue.DIMEN_UNSET &&
    position == Cue.DIMEN_UNSET &&
    verticalType == Cue.TYPE_UNSET
