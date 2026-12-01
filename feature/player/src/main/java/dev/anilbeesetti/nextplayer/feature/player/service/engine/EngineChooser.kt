package dev.anilbeesetti.nextplayer.feature.player.service.engine

import androidx.media3.common.PlaybackException
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine

/** Containers and codecs Media3 can't open; these files start on mpv. */
private val MPV_FILE_EXTENSIONS = setOf(
    "wmv",
    "asf",
    "wma",
    "rm",
    "rmvb",
    "ra",
    "ogv",
    "ogm",
)

/** Subtitle formats Media3 can't read: PGS, VobSub, SAMI, MicroDVD/SubViewer and MPL2. */
val MPV_SUBTITLE_EXTENSIONS = setOf(
    "sup",
    "idx",
    "sub",
    "smi",
    "sami",
    "mpl",
)

/**
 * Picks the engine for a file: the user's choice for this file, then the global setting, then the
 * file type (rule 2 of DESIGN.md section 3). Everything else starts on Media3.
 */
internal fun chooseEngine(
    fileNames: List<String>,
    subtitleNames: List<String>,
    fileEngine: PlaybackEngine?,
    defaultEngine: PlaybackEngine,
): PlaybackEngine {
    fileEngine?.takeIf { it != PlaybackEngine.AUTO }?.let { return it }
    defaultEngine.takeIf { it != PlaybackEngine.AUTO }?.let { return it }
    if (fileNames.any { it.extension() in MPV_FILE_EXTENSIONS }) return PlaybackEngine.MPV
    if (subtitleNames.any { it.extension() in MPV_SUBTITLE_EXTENSIONS }) return PlaybackEngine.MPV
    return PlaybackEngine.MEDIA3
}

/** Media3 failures after which mpv may still play the file (rule 3 of DESIGN.md section 3). */
internal val PlaybackException.isUnsupportedByMedia3: Boolean
    get() = errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
        errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED

private fun String.extension(): String = substringAfterLast(
    delimiter = '.',
    missingDelimiterValue = "",
).lowercase()
