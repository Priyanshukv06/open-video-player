package dev.anilbeesetti.nextplayer.feature.player.service

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MediaHttpBridgeServeTest {

    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun servesFilesWithTheirTypeFromTheRequestedByte() {
        val bytes = ByteArray(1_000) { it.toByte() }
        val file = File(
            context.cacheDir,
            "clip.mp4",
        ).apply { writeBytes(bytes) }
        val bridge = MediaHttpBridge(DefaultDataSource.Factory(context))
        try {
            val connection = URL(
                bridge.urlFor(
                    Uri.fromFile(file),
                    "video/mp4",
                ),
            )
                .openConnection() as HttpURLConnection
            connection.setRequestProperty(
                "Range",
                "bytes=900-",
            )

            assertEquals(
                206,
                connection.responseCode,
            )
            assertEquals(
                "video/mp4",
                connection.contentType,
            )
            assertEquals(
                "bytes 900-999/1000",
                connection.getHeaderField("Content-Range"),
            )
            assertArrayEquals(
                bytes.copyOfRange(
                    900,
                    1_000,
                ),
                connection.inputStream.use { it.readBytes() },
            )
        } finally {
            bridge.close()
        }
    }

    @Test
    fun unknownTokensGetNothing() {
        val file = File(
            context.cacheDir,
            "secret.mp4",
        ).apply { writeBytes(ByteArray(10)) }
        val bridge = MediaHttpBridge(DefaultDataSource.Factory(context))
        try {
            val served = URL(bridge.urlFor(Uri.fromFile(file)))
            val guessed = URL(
                served.protocol,
                served.host,
                served.port,
                "/not-the-token/x/secret.mp4",
            )
            val connection = guessed.openConnection() as HttpURLConnection

            assertEquals(
                404,
                connection.responseCode,
            )
        } finally {
            bridge.close()
        }
    }
}
