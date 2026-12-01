package dev.anilbeesetti.nextplayer.feature.player.service.engine

import android.content.Context
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import java.util.NavigableSet
import java.util.TreeSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Start times of the subtitle lines of the current file, so Media3 can jump to the previous or next
 * line like mpv's `sub-seek`. A sidecar file is read in full; embedded lines are known once shown,
 * which is also how mpv handles them.
 */
@UnstableApi
internal class SubtitleLines(
    private val player: Player,
    private val context: Context,
    private val scope: CoroutineScope,
) : Player.Listener {
    private val startsMs = TreeSet<Long>()
    private var currentLineStartMs: Long? = null
    private var selectedTrackId: String? = null
    private var sidecarJob: Job? = null

    init {
        player.addListener(this)
    }

    /** Where the next or previous line starts, or null when none is known. */
    fun target(forward: Boolean): Long? = subtitleLineTarget(
        startsMs = startsMs,
        positionMs = player.currentPosition,
        currentLineStartMs = currentLineStartMs,
        forward = forward,
    )

    override fun onCues(cueGroup: CueGroup) {
        currentLineStartMs = cueGroup.presentationTimeUs
            .takeIf { cueGroup.cues.isNotEmpty() }
            ?.div(1000)
            ?.also(startsMs::add)
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        selectedTrackId = null
        reset()
    }

    override fun onTracksChanged(tracks: Tracks) {
        val format = tracks.groups
            .filter { it.type == C.TRACK_TYPE_TEXT && it.isSelected }
            .firstNotNullOfOrNull { group ->
                (0 until group.length).firstOrNull(
                    group::isTrackSelected,
                )?.let(group::getTrackFormat)
            }
        if (format?.id == selectedTrackId) return
        selectedTrackId = format?.id
        reset()
        val sidecar = player.currentMediaItem?.localConfiguration?.subtitleConfigurations
            ?.firstOrNull { format != null && it.isTrack(format) }
            ?: return
        sidecarJob = scope.launch {
            startsMs.addAll(readLineStarts(sidecar))
        }
    }

    fun release() {
        player.removeListener(this)
        reset()
    }

    private fun reset() {
        sidecarJob?.cancel()
        sidecarJob = null
        startsMs.clear()
        currentLineStartMs = null
    }

    private suspend fun readLineStarts(subtitle: MediaItem.SubtitleConfiguration): List<Long> =
        withContext(Dispatchers.IO) {
            try {
                val bytes = context.contentResolver.openInputStream(subtitle.uri)
                    ?.use { it.readBytes() }
                    ?: return@withContext emptyList()
                parseLineStarts(
                    bytes,
                    subtitle.mimeType,
                )
            } catch (e: Exception) {
                // An unreadable file only loses the jump ahead; lines still collect as they show.
                Log.w(
                    TAG,
                    "Can't read subtitle lines from ${subtitle.uri}",
                    e,
                )
                emptyList()
            }
        }
}

/** Start times of the lines in a subtitle file, or none for formats Media3 can't read. */
@UnstableApi
internal fun parseLineStarts(bytes: ByteArray, mimeType: String?): List<Long> {
    val format = Format.Builder().setSampleMimeType(mimeType).build()
    val parsers = DefaultSubtitleParserFactory()
    if (!parsers.supportsFormat(format)) return emptyList()
    return buildList {
        parsers.create(format).parse(
            bytes,
            SubtitleParser.OutputOptions.allCues(),
        ) { cues ->
            if (cues.cues.isNotEmpty()) add(cues.startTimeUs / 1000)
        }
    }
}

/** Sidecar tracks carry their configuration's id, prefixed with the source index by Media3. */
private fun MediaItem.SubtitleConfiguration.isTrack(format: Format): Boolean {
    val id = id ?: return false
    return format.id == id || format.id?.substringAfter(':') == id
}

/**
 * The previous line is the one before the line on screen, or before [positionMs] between lines.
 * The next line starts a little after [positionMs], so a jump that lands just short of a line
 * doesn't jump to that same line again.
 */
internal fun subtitleLineTarget(
    startsMs: NavigableSet<Long>,
    positionMs: Long,
    currentLineStartMs: Long?,
    forward: Boolean,
): Long? = if (forward) {
    startsMs.higher(positionMs + LINE_START_MARGIN_MS)
} else {
    startsMs.lower(currentLineStartMs ?: positionMs)
}

private const val LINE_START_MARGIN_MS = 50L
private const val TAG = "SubtitleLines"
