package dev.anilbeesetti.nextplayer.youtube

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.VideoStream

/** What the player needs to play a YouTube video. */
internal data class YoutubePlayback(
    val title: String,
    val uri: Uri,
    val mimeType: String?,
    val headers: Map<String, String>,
)

/**
 * Turns a YouTube link into something the player can open: an HLS link for live streams, a
 * generated DASH manifest (every H.264 quality plus the best AAC audio) for normal videos, or the
 * single combined stream as a fallback.
 */
internal class YoutubeResolver(private val context: Context) {

    suspend fun resolve(link: String): YoutubePlayback = withContext(Dispatchers.IO) {
        initNewPipe()
        val info = StreamInfo.getInfo(
            ServiceList.YouTube,
            link,
        )
        if (info.streamType == StreamType.LIVE_STREAM && info.hlsUrl.isNotEmpty()) {
            return@withContext YoutubePlayback(
                info.name,
                info.hlsUrl.toUri(),
                MIME_HLS,
                headersFor(info.hlsUrl),
            )
        }
        val videos = info.videoOnlyStreams.filter {
            it.isDashReady() &&
                it.codec.orEmpty().startsWith("avc1")
        }
        val audio = info.audioStreams.filter { it.isDashReady() && it.format == MediaFormat.M4A }
            .sortedWith(
                compareByDescending<AudioStream> {
                    it.audioTrackType == null || it.audioTrackType == AudioTrackType.ORIGINAL
                }.thenByDescending { it.averageBitrate },
            )
            .firstOrNull()
        if (videos.isNotEmpty() && audio != null && info.duration > 0) {
            val manifest = DashManifest.build(
                info.duration,
                videos,
                audio,
            )
            val file = File(
                File(
                    context.cacheDir,
                    "youtube",
                ).apply { mkdirs() },
                "${info.id}.mpd",
            )
            file.writeText(manifest)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            return@withContext YoutubePlayback(
                info.name,
                uri,
                MIME_DASH,
                headersFor(videos.first().content),
            )
        }
        val combined = info.videoStreams
            .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
            .maxByOrNull { it.height }
            ?: error("No playable stream found")
        YoutubePlayback(
            info.name,
            combined.content.toUri(),
            null,
            headersFor(combined.content),
        )
    }

    // Stream URLs only work with the user agent of the YouTube client that asked for them.
    private fun headersFor(streamUrl: String): Map<String, String> {
        val userAgent = if (YoutubeParsingHelper.isVisionOsStreamingUrl(streamUrl)) {
            YoutubeParsingHelper.getVisionOsUserAgent(null)
        } else {
            NewPipeDownloader.BROWSER_USER_AGENT
        }
        return mapOf(
            "User-Agent" to userAgent,
            "Origin" to "https://www.youtube.com",
            "Referer" to "https://www.youtube.com/",
        )
    }

    private fun VideoStream.isDashReady() =
        isUrl && deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP &&
            format == MediaFormat.MPEG_4 && initEnd > 0 && indexEnd > 0

    private fun AudioStream.isDashReady() =
        isUrl && deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP &&
            initEnd > 0 && indexEnd > 0

    private companion object {
        const val MIME_DASH = "application/dash+xml"
        const val MIME_HLS = "application/x-mpegURL"

        @Volatile
        var initialized = false

        fun initNewPipe() {
            if (initialized) return
            synchronized(this) {
                if (initialized) return
                val locale = Locale.getDefault()
                NewPipe.init(
                    NewPipeDownloader(OkHttpClient()),
                    Localization.fromLocale(locale),
                    ContentCountry(locale.country.ifEmpty { "US" }),
                )
                initialized = true
            }
        }
    }
}
