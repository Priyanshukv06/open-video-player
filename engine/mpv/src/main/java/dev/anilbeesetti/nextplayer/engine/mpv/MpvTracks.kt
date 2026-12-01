package dev.anilbeesetti.nextplayer.engine.mpv

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi

/** One entry of mpv's `track-list` property. */
internal data class MpvTrack(
    val id: Int,
    val type: String,
    val title: String? = null,
    val language: String? = null,
    val codec: String? = null,
    val selected: Boolean = false,
    val isDefault: Boolean = false,
    val forced: Boolean = false,
    val image: Boolean = false,
    val externalFilename: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val frameRate: Double? = null,
    val channelCount: Int? = null,
    val sampleRate: Int? = null,
)

internal const val MPV_VIDEO = "video"
internal const val MPV_AUDIO = "audio"
internal const val MPV_SUB = "sub"

private const val GROUP_ID_PREFIX = "mpv"

/** Track group IDs carry the mpv type and ID, so a selection override maps back to `aid`/`sid`. */
internal fun groupId(type: String, id: Int) = "$GROUP_ID_PREFIX:$type:$id"

/** The mpv track ID of a group from [groupId], or null for another type or engine. */
internal fun mpvTrackId(groupId: String, type: String): Int? {
    val parts = groupId.split(':')
    // MediaSession may prefix IDs it rewrites, so read the last three parts.
    if (parts.size < 3) return null
    val (prefix, groupType, id) = parts.takeLast(3)
    if (prefix != GROUP_ID_PREFIX || groupType != type) return null
    return id.toIntOrNull()
}

@UnstableApi
internal fun List<MpvTrack>.toMedia3Tracks(): Tracks = Tracks(
    filter {
        !it.image && it.type in setOf(
            MPV_VIDEO,
            MPV_AUDIO,
            MPV_SUB,
        )
    }.map { track ->
        Tracks.Group(
            TrackGroup(
                groupId(
                    track.type,
                    track.id,
                ),
                track.toFormat(),
            ),
            false,
            intArrayOf(C.FORMAT_HANDLED),
            booleanArrayOf(track.selected),
        )
    },
)

@UnstableApi
internal fun MpvTrack.toFormat(): Format {
    val flags = (if (isDefault) C.SELECTION_FLAG_DEFAULT else 0) or
        (if (forced) C.SELECTION_FLAG_FORCED else 0)
    return Format.Builder()
        .setId("$type:$id")
        .setSampleMimeType(
            mimeType(
                type,
                codec,
            ),
        )
        .setCodecs(codec)
        .setLanguage(language?.takeIf { it.isNotBlank() })
        .setLabel(title?.takeIf { it.isNotBlank() } ?: externalFilename?.substringAfterLast('/'))
        .setSelectionFlags(flags)
        .apply {
            width?.let { setWidth(it) }
            height?.let { setHeight(it) }
            frameRate?.let { setFrameRate(it.toFloat()) }
            channelCount?.let { setChannelCount(it) }
            sampleRate?.let { setSampleRate(it) }
        }
        .build()
}

/**
 * Media3 sorts tracks into video, audio and text by MIME type, so every FFmpeg codec name needs
 * a type prefix Media3 recognises even when Media3 itself can't decode it.
 */
internal fun mimeType(type: String, codec: String?): String {
    val name = codec?.lowercase().orEmpty()
    return when (type) {
        MPV_VIDEO -> VIDEO_MIME_TYPES[name] ?: "video/x-$name"
        MPV_AUDIO -> AUDIO_MIME_TYPES[name] ?: "audio/x-$name"
        else -> SUBTITLE_MIME_TYPES[name] ?: "text/x-$name"
    }
}

private val VIDEO_MIME_TYPES = mapOf(
    "h264" to MimeTypes.VIDEO_H264,
    "hevc" to MimeTypes.VIDEO_H265,
    "vp8" to MimeTypes.VIDEO_VP8,
    "vp9" to MimeTypes.VIDEO_VP9,
    "av1" to MimeTypes.VIDEO_AV1,
    "mpeg4" to MimeTypes.VIDEO_MP4V,
    "mpeg2video" to MimeTypes.VIDEO_MPEG2,
    "vc1" to MimeTypes.VIDEO_VC1,
    "h263" to MimeTypes.VIDEO_H263,
)

private val AUDIO_MIME_TYPES = mapOf(
    "aac" to MimeTypes.AUDIO_AAC,
    "mp3" to MimeTypes.AUDIO_MPEG,
    "mp2" to MimeTypes.AUDIO_MPEG_L2,
    "ac3" to MimeTypes.AUDIO_AC3,
    "eac3" to MimeTypes.AUDIO_E_AC3,
    "dts" to MimeTypes.AUDIO_DTS,
    "truehd" to MimeTypes.AUDIO_TRUEHD,
    "opus" to MimeTypes.AUDIO_OPUS,
    "vorbis" to MimeTypes.AUDIO_VORBIS,
    "flac" to MimeTypes.AUDIO_FLAC,
    "alac" to MimeTypes.AUDIO_ALAC,
)

private val SUBTITLE_MIME_TYPES = mapOf(
    "subrip" to MimeTypes.APPLICATION_SUBRIP,
    "ass" to MimeTypes.TEXT_SSA,
    "ssa" to MimeTypes.TEXT_SSA,
    "webvtt" to MimeTypes.TEXT_VTT,
    "mov_text" to MimeTypes.APPLICATION_TX3G,
    "hdmv_pgs_subtitle" to MimeTypes.APPLICATION_PGS,
    "dvd_subtitle" to MimeTypes.APPLICATION_VOBSUB,
    "dvb_subtitle" to MimeTypes.APPLICATION_DVBSUBS,
)
