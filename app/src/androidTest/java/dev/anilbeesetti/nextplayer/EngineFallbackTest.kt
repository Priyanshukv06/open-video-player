package dev.anilbeesetti.nextplayer

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.util.concurrent.ListenableFuture
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.PlayerService
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A file that none of Media3's readers and decoders can play moves to mpv by itself, after Media3
 * has tried them. The fixture is a WMV saved under an .mkv name, so the choice by file type doesn't
 * send it to mpv before Media3 has had its turn.
 */
@RunWith(AndroidJUnit4::class)
class EngineFallbackTest {
    @Test
    fun fileMedia3CannotPlayMovesToMpvAndPlays() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        // A new name each run, so no engine choice remembered for the file applies.
        val fixture = File(
            context.cacheDir,
            "wmv-under-mkv-name-${System.currentTimeMillis()}.mkv",
        )
        instrumentation.context.assets.open(FIXTURE).use { input ->
            fixture.outputStream().use { input.copyTo(it) }
        }
        fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)
        lateinit var future: ListenableFuture<MediaController>
        onMain {
            future = MediaController.Builder(
                context,
                SessionToken(
                    context,
                    ComponentName(
                        context,
                        PlayerService::class.java,
                    ),
                ),
            ).buildAsync()
        }
        val player = future.get(
            10,
            TimeUnit.SECONDS,
        )
        fun await(description: String, condition: () -> Boolean) {
            val deadline = SystemClock.elapsedRealtime() + 30_000
            var done = false
            var observed = ""
            while (!done && SystemClock.elapsedRealtime() < deadline) {
                onMain {
                    done = condition()
                    observed =
                        "engine=${player.sessionExtras.getString(CustomCommands.ENGINE_KEY)}, " +
                        "state=${player.playbackState}, position=${player.currentPosition}, " +
                        "error=${player.playerError}"
                }
                if (!done) SystemClock.sleep(50)
            }
            assertTrue(
                "$description: $observed",
                done,
            )
        }
        try {
            onMain {
                val uri = Uri.fromFile(fixture)
                player.setMediaItem(
                    MediaItem.Builder().setUri(uri).setMediaId(uri.toString()).build(),
                )
                player.prepare()
                player.play()
            }
            await("Media3 hands the file to mpv") {
                player.sessionExtras.getString(CustomCommands.ENGINE_KEY) ==
                    PlaybackEngine.MPV.name &&
                    player.sessionExtras.getBoolean(
                        CustomCommands.ENGINE_SWITCHED_AUTOMATICALLY_KEY,
                    )
            }
            await("mpv plays it") {
                player.playerError == null && player.currentPosition > 300
            }
        } finally {
            onMain {
                player.stop()
                player.clearMediaItems()
                player.release()
            }
            context.stopService(
                Intent(
                    context,
                    PlayerService::class.java,
                ),
            )
            fixture.delete()
        }
    }

    private companion object {
        const val FIXTURE = "wmv-under-mkv-name.mkv"
    }
}
