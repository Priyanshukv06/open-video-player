package dev.anilbeesetti.nextplayer.feature.player.state

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import dev.anilbeesetti.nextplayer.core.media.cast.CastReceiver
import dev.anilbeesetti.nextplayer.core.media.cast.discoverCastReceivers
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.service.MediaHttpBridge
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@UnstableApi
@Composable
fun rememberCastState(): CastState {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val state = remember {
        CastState(
            context,
            scope,
        )
    }
    DisposableEffect(state) { onDispose(state::release) }
    return state
}

/**
 * Finds TVs and Chromecasts and plays the current file on one. Files on this device are served to
 * the TV from here, so casting them lasts while the player stays open.
 */
@UnstableApi
@Stable
class CastState(private val context: Context, private val scope: CoroutineScope) {
    var receivers by mutableStateOf<List<CastReceiver>>(emptyList())
        private set
    var isSearching by mutableStateOf(false)
        private set

    /** The device playing now, or null when not casting. */
    var active by mutableStateOf<CastReceiver?>(null)
        private set
    var isPaused by mutableStateOf(false)
        private set

    private var bridge: MediaHttpBridge? = null

    fun search() {
        if (isSearching) return
        isSearching = true
        scope.launch {
            receivers.forEach { if (it !== active) it.close() }
            receivers = discoverCastReceivers(context)
            isSearching = false
        }
    }

    fun start(receiver: CastReceiver, player: Player) {
        val item = player.currentMediaItem ?: return
        val uri = item.localConfiguration?.uri ?: return
        val mimeType = item.localConfiguration?.mimeType ?: mimeTypeOf(uri)
        val title = item.mediaMetadata.title?.toString() ?: uri.lastPathSegment.orEmpty()
        val startMs = player.currentPosition
        scope.launch {
            val url = urlFor(
                uri,
                mimeType,
            ) ?: return@launch
            player.pause()
            try {
                receiver.play(
                    url,
                    title,
                    mimeType,
                    startMs,
                )
                active = receiver
                isPaused = false
                toast(
                    R.string.cast_playing_on,
                    receiver.name,
                )
            } catch (e: Exception) {
                toast(
                    R.string.cast_failed,
                    receiver.name,
                )
            }
        }
    }

    fun togglePause() {
        val receiver = active ?: return
        val pause = !isPaused
        isPaused = pause
        scope.launch { runCatching { if (pause) receiver.pause() else receiver.resume() } }
    }

    fun stop() {
        val receiver = active ?: return
        active = null
        scope.launch {
            runCatching { receiver.stop() }
            receiver.close()
            bridge?.close()
            bridge = null
        }
    }

    fun release() {
        receivers.forEach(CastReceiver::close)
        active?.close()
        bridge?.close()
    }

    /** Streams are handed over as they are; files here go through the local web server. */
    private suspend fun urlFor(uri: Uri, mimeType: String): String? = when (uri.scheme) {
        "http", "https" -> uri.toString()

        "content", "file" -> withContext(Dispatchers.IO) {
            val address = localNetworkAddress()
            if (address == null) {
                toast(
                    R.string.cast_failed,
                    active?.name.orEmpty(),
                )
                return@withContext null
            }
            val server = bridge ?: MediaHttpBridge(
                dataSourceFactory = DefaultDataSource.Factory(context),
                address = address,
            ).also { bridge = it }
            server.urlFor(
                uri,
                mimeType,
            )
        }

        else -> {
            toast(R.string.cast_network_share)
            null
        }
    }

    private fun mimeTypeOf(uri: Uri): String = context.contentResolver.getType(uri)
        ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(
            MimeTypeMap.getFileExtensionFromUrl(uri.toString()),
        )
        ?: DEFAULT_MIME_TYPE

    private suspend fun toast(@StringRes message: Int, vararg args: Any) =
        withContext(Dispatchers.Main) {
            Toast.makeText(
                context,
                context.getString(
                    message,
                    *args,
                ),
                Toast.LENGTH_SHORT,
            ).show()
        }
}

/** This device's address on the Wi-Fi or Ethernet network the TV is on. */
private fun localNetworkAddress(): InetAddress? = NetworkInterface.getNetworkInterfaces()
    ?.toList()
    .orEmpty()
    .filter { it.isUp && !it.isLoopback }
    .flatMap { it.inetAddresses.toList() }
    .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }

private const val DEFAULT_MIME_TYPE = "video/mp4"
