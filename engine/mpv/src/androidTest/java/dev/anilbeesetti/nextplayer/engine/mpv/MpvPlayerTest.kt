package dev.anilbeesetti.nextplayer.engine.mpv

import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Engine suite for mpv: files Media3 can't open must decode a first frame, expose their tracks,
 * play on and seek. There is no surface, so mpv decodes to its null video output.
 */
@UnstableApi
@RunWith(AndroidJUnit4::class)
class MpvPlayerTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private lateinit var player: MpvPlayer

    @Before
    fun setUp() {
        player = onMain { MpvPlayer(context) }
    }

    @After
    fun tearDown() {
        onMain { player.release() }
    }

    @Test
    fun wmvPlaysAndSeeks() = checkPlaysAndSeeks("clip.wmv")

    @Test
    fun realMediaPlaysAndSeeks() = checkPlaysAndSeeks("clip.rm")

    @Test
    fun theoraPlaysAndSeeks() = checkPlaysAndSeeks("clip.ogv")

    @Test
    fun sidecarSubtitlesMedia3CantReadBecomeTracks() {
        val video = copyAsset("clip.wmv")
        val subtitles = listOf(
            copyAsset("clip.smi"),
            copyAsset("clip.sub"),
        ).map { file ->
            MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(file))
                .setLabel(file.name)
                .build()
        }
        onMain {
            player.setMediaItem(
                MediaItem.Builder()
                    .setUri(Uri.fromFile(video))
                    .setSubtitleConfigurations(subtitles)
                    .build(),
            )
            player.prepare()
        }

        waitUntil("two text tracks") {
            player.currentTracks.groups.count { it.type == C.TRACK_TYPE_TEXT } == 2
        }
        val labels = onMain {
            player.currentTracks.groups
                .filter { it.type == C.TRACK_TYPE_TEXT }
                .map { it.mediaTrackGroup.getFormat(0).label }
        }
        assertEquals(
            setOf(
                "clip.smi",
                "clip.sub",
            ),
            labels.toSet(),
        )
    }

    @Test
    fun stopClearAndReplayKeepAValidState() {
        val video = copyAsset("clip.wmv")
        val item = MediaItem.fromUri(Uri.fromFile(video))
        onMain {
            player.setMediaItem(item)
            player.prepare()
            player.play()
        }
        waitUntil("ready") { player.playbackState == Player.STATE_READY }

        onMain {
            player.stop()
            player.clearMediaItems()
        }
        assertEquals(
            Player.STATE_IDLE,
            onMain { player.playbackState },
        )

        onMain {
            player.setMediaItems(
                listOf(
                    item,
                    item,
                ),
            )
            player.prepare()
            player.play()
        }
        waitUntil("ready again") { player.playbackState == Player.STATE_READY }
        onMain { player.seekToNextMediaItem() }
        waitUntil("second item ready") {
            player.currentMediaItemIndex == 1 && player.playbackState == Player.STATE_READY
        }
    }

    private fun checkPlaysAndSeeks(asset: String) {
        val file = copyAsset(asset)
        onMain {
            player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            player.prepare()
            player.play()
        }

        // mpv reports the picture size once the decoder has produced a frame.
        waitUntil("$asset first frame") {
            player.playbackState == Player.STATE_READY && player.videoSize != VideoSize.UNKNOWN
        }
        val mimeTypes = onMain {
            player.currentTracks.groups.map { it.mediaTrackGroup.getFormat(0).sampleMimeType }
        }
        assertTrue(
            "$asset tracks $mimeTypes",
            mimeTypes.any { MimeTypes.isVideo(it) } && mimeTypes.any { MimeTypes.isAudio(it) },
        )
        assertTrue(
            "$asset duration",
            onMain { player.duration } in 2_500L..3_500L,
        )

        waitUntil("$asset plays on") { player.currentPosition > 300 }
        onMain { player.seekTo(2_000) }
        waitUntil("$asset seek") {
            player.currentPosition >= 2_000 || player.playbackState == Player.STATE_ENDED
        }
    }

    private fun copyAsset(name: String): File {
        val file = File(
            context.cacheDir,
            name,
        )
        instrumentation.context.assets.open(name).use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        return file
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return checkNotNull(result).getOrThrow()
    }

    private fun waitUntil(what: String, timeoutMs: Long = 15_000, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (onMain(condition)) return
            Thread.sleep(100)
        }
        throw AssertionError(
            "Timed out waiting for $what; state ${onMain { player.playbackState }}, " +
                "error ${onMain { player.playerError?.message }}",
        )
    }
}
