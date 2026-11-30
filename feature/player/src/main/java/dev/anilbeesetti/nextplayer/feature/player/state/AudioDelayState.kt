package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import dev.anilbeesetti.nextplayer.feature.player.service.getAudioDelayMilliseconds
import dev.anilbeesetti.nextplayer.feature.player.service.setAudioDelayMilliseconds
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

    fun setDelay(delayMillis: Long) {
        val controller = player as? MediaController ?: return
        scope.launch {
            controller.setAudioDelayMilliseconds(delayMillis = delayMillis)
            delayMilliseconds = controller.getAudioDelayMilliseconds()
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
        val controller = player as? MediaController ?: return
        delayMilliseconds = controller.getAudioDelayMilliseconds()
        player.listen { events ->
            if (events.containsAny(
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_TRACKS_CHANGED,
                )
            ) {
                scope.launch { delayMilliseconds = controller.getAudioDelayMilliseconds() }
            }
        }
    }
}
