package dev.anilbeesetti.nextplayer.feature.player.ui

import android.text.SpannableStringBuilder
import androidx.media3.common.text.Cue

/**
 * Media3 paints each text cue on its own, so two cues shown at once in the same spot are drawn on
 * top of each other. That happens with overlapping SRT cues (no position) and with overlapping
 * ASS/SSA lines (same alignment). Cues that share a spot are merged into one multi-line cue, so
 * they stack the way VLC and mpv show them.
 */
internal fun stackOverlappingCues(cues: List<Cue>): List<Cue> {
    val groups = cues
        .filter { it.bitmap == null && it.text != null && it.verticalType == Cue.TYPE_UNSET }
        .groupBy {
            Placement(
                it.line,
                it.lineType,
                it.lineAnchor,
                it.position,
                it.positionAnchor,
            )
        }
        .filterValues { it.size > 1 }
    if (groups.isEmpty()) return cues
    val merged = groups.values.map { group ->
        // The line that appeared first keeps its place: below the newer one for cues that grow up
        // from the bottom (the default), above it for cues that hang from the top.
        val ordered = if (group.first().lineAnchor ==
            Cue.ANCHOR_TYPE_START
        ) {
            group
        } else {
            group.asReversed()
        }
        val text = SpannableStringBuilder()
        ordered.forEachIndexed { index, cue ->
            if (index > 0) text.append('\n')
            text.append(cue.text)
        }
        group.first().buildUpon().setText(text).build()
    }
    val stacked = groups.values.flatten().toSet()
    return cues.filterNot { it in stacked } + merged
}

private data class Placement(
    val line: Float,
    val lineType: Int,
    val lineAnchor: Int,
    val position: Float,
    val positionAnchor: Int,
)
