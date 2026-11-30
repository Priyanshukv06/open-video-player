package dev.anilbeesetti.nextplayer.youtube

import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.VideoStream

/**
 * Builds an on-demand DASH manifest from YouTube's separate video and audio streams, so Media3 can
 * switch between qualities and play them together. Each stream is one file whose byte ranges for
 * the init segment and index come from the extractor.
 */
internal object DashManifest {

    private const val PROFILE = "urn:mpeg:dash:profile:isoff-on-demand:2011"

    fun build(durationSeconds: Long, videos: List<VideoStream>, audio: AudioStream): String =
        buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?>""")
            append("""<MPD xmlns="urn:mpeg:dash:schema:mpd:2011" type="static" """)
            append("""minBufferTime="PT1.5S" profiles="$PROFILE" """)
            append("""mediaPresentationDuration="PT${durationSeconds}S"><Period>""")

            append("""<AdaptationSet contentType="video" mimeType="video/mp4" """)
            append("""subsegmentAlignment="true">""")
            videos.forEach { video ->
                append("""<Representation id="v${video.itag}" codecs="${escape(video.codec)}" """)
                append("""bandwidth="${video.bitrate}" width="${video.width}" """)
                append("""height="${video.height}" frameRate="${video.fps}">""")
                appendSegments(
                    url = video.content,
                    init = video.initStart..video.initEnd,
                    index = video.indexStart..video.indexEnd,
                )
                append("</Representation>")
            }
            append("</AdaptationSet>")

            val bandwidth = audio.bitrate.takeIf { it > 0 } ?: (audio.averageBitrate * 1000)
            append("""<AdaptationSet contentType="audio" mimeType="audio/mp4" """)
            append("""subsegmentAlignment="true">""")
            append("""<Representation id="a${audio.itag}" """)
            append("""codecs="${escape(audio.codec ?: "mp4a.40.2")}" bandwidth="$bandwidth">""")
            appendSegments(
                url = audio.content,
                init = audio.initStart..audio.initEnd,
                index = audio.indexStart..audio.indexEnd,
            )
            append("</Representation></AdaptationSet></Period></MPD>")
        }

    private fun StringBuilder.appendSegments(url: String, init: IntRange, index: IntRange) {
        append("<BaseURL>${escape(url)}</BaseURL>")
        append("""<SegmentBase indexRange="${index.first}-${index.last}">""")
        append("""<Initialization range="${init.first}-${init.last}"/></SegmentBase>""")
    }

    private fun escape(text: String?): String = text.orEmpty()
        .replace(
            "&",
            "&amp;",
        )
        .replace(
            "<",
            "&lt;",
        )
        .replace(
            ">",
            "&gt;",
        )
        .replace(
            "\"",
            "&quot;",
        )
}
