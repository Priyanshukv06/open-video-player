package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.listen
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.feature.player.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.service.getAudioDelays
import dev.anilbeesetti.nextplayer.feature.player.service.setAudioDelayMilliseconds
import dev.anilbeesetti.nextplayer.feature.player.service.setDeviceAudioDelayMilliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@UnstableApi
@Composable
fun rememberAudioDelayState(
    player: Player,
    onDelayChanged: (mediaItem: MediaItem, delayMs: Long) -> Unit = { _, _ -> },
): AudioDelayState {
    val scope = rememberCoroutineScope()
    val currentOnDelayChanged by rememberUpdatedState(onDelayChanged)
    val state = remember(player) {
        AudioDelayState(
            player = player,
            scope = scope,
            onDelayChanged = { item, delay ->
                currentOnDelayChanged(
                    item,
                    delay,
                )
            },
        )
    }
    LaunchedEffect(player) { state.observe() }
    return state
}

/** Audio delay of the current file; the service applies it and the database remembers it. */
@Stable
class AudioDelayState(
    private val player: Player,
    private val scope: CoroutineScope,
    private val onDelayChanged: (mediaItem: MediaItem, delayMs: Long) -> Unit,
) {
    var delayMilliseconds: Long by mutableLongStateOf(value = 0L)
        private set

    /** The connected Bluetooth output, which has its own delay on top of the file's. */
    var deviceName: String? by mutableStateOf(value = null)
        private set

    var deviceDelayMilliseconds: Long by mutableLongStateOf(value = 0L)
        private set

    fun refresh() {
        scope.launch { read() }
    }

    fun setDeviceDelay(delayMillis: Long) {
        val controller = player as? MediaController ?: return
        scope.launch {
            controller.setDeviceAudioDelayMilliseconds(delayMillis = delayMillis)
            read()
        }
    }

    private suspend fun read() {
        val delays = (player as? MediaController)?.getAudioDelays() ?: return
        delayMilliseconds = delays.fileDelayMs
        deviceName = delays.deviceName
        deviceDelayMilliseconds = delays.deviceDelayMs
    }

    fun setDelay(delayMillis: Long) {
        val controller = player as? MediaController ?: return
        scope.launch {
            controller.setAudioDelayMilliseconds(delayMillis = delayMillis)
            read()
            val item = player.currentMediaItem ?: return@launch
            player.replaceMediaItem(
                player.currentMediaItemIndex,
                item.copy(audioDelayMilliseconds = delayMilliseconds),
            )
            onDelayChanged(
                item,
                delayMilliseconds,
            )
        }
    }

    suspend fun observe() {
        if (player !is MediaController) return
        read()
        player.listen { events ->
            if (events.containsAny(
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_TRACKS_CHANGED,
                )
            ) {
                scope.launch { read() }
            }
        }
    }
}
