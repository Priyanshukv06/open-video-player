package dev.anilbeesetti.nextplayer.feature.player

import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.domain.GetSortedPlaylistUseCase
import dev.anilbeesetti.nextplayer.core.model.LoopMode
import dev.anilbeesetti.nextplayer.core.model.MediaInfo
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.VideoContentScale
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderServiceState
import dev.anilbeesetti.nextplayer.feature.player.state.SubtitleOptionsEvent
import dev.anilbeesetti.nextplayer.feature.player.state.VideoZoomEvent
import dev.anilbeesetti.nextplayer.feature.player.utils.isMediaStoreVideo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class PlayerViewModel(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val getSortedPlaylistUseCase: GetSortedPlaylistUseCase,
    @InjectedParam internal var output: Output,
) : MviViewModel<PlayerUiState, PlayerAction>() {

    data class Output(
        val navigateUp: () -> Unit,
        val selectSubtitle: () -> Unit,
        val selectAudio: () -> Unit,
        val playInBackground: () -> Unit,
        val setVideoDecoderMode: (DecoderMode) -> Unit,
        val setAudioDecoderMode: (DecoderMode) -> Unit,
        val tryDecoderFallback: () -> Unit,
        val requestRename: () -> Unit,
        val setSleepTimer: (minutes: Int) -> Unit = {},
        val setAbLoop: (startMs: Long, endMs: Long) -> Unit = { _, _ -> },
    )

    private val stateInternal = MutableStateFlow(
        value = PlayerUiState(
            playerPreferences = preferencesRepository.playerPreferences.value,
        ),
    )
    override val state: StateFlow<PlayerUiState> = stateInternal.asStateFlow()
    private var mediaInfoJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesRepository.playerPreferences.collect { prefs ->
                stateInternal.update { it.copy(playerPreferences = prefs) }
            }
        }
    }

    override fun onAction(action: PlayerAction) {
        when (action) {
            is PlayerAction.NavigateUp -> output.navigateUp()

            is PlayerAction.SelectSubtitle -> output.selectSubtitle()

            is PlayerAction.SelectAudio -> output.selectAudio()

            is PlayerAction.RequestRename -> output.requestRename()

            is PlayerAction.ShowMediaInfo -> showMediaInfo(action.info)

            is PlayerAction.DismissMediaInfo -> {
                mediaInfoJob?.cancel()
                stateInternal.update { it.copy(mediaInfo = null) }
            }

            is PlayerAction.PlayInBackground -> output.playInBackground()

            is PlayerAction.SetVideoDecoderMode -> output.setVideoDecoderMode(action.mode)

            is PlayerAction.SetAudioDecoderMode -> output.setAudioDecoderMode(action.mode)

            is PlayerAction.TryDecoderFallback -> output.tryDecoderFallback()

            is PlayerAction.UpdateDecoderServiceState -> stateInternal.update {
                it.copy(decoderServiceState = action.state)
            }

            is PlayerAction.UpdatePlayWhenReady -> stateInternal.update {
                it.copy(playWhenReady = action.playWhenReady)
            }

            is PlayerAction.UpdatePlayerBrightness -> updatePlayerBrightness(action.value)

            is PlayerAction.UpdateSubtitleOffset -> updateSubtitleOffset(action.y)

            is PlayerAction.SetLoopMode -> setLoopMode(action.loopMode)

            is PlayerAction.ToggleTimeDisplay -> toggleTimeDisplay()

            is PlayerAction.OnVideoZoomEvent -> onVideoZoomEvent(action.event)

            is PlayerAction.OnSubtitleOptionEvent -> onSubtitleOptionEvent(action.event)

            is PlayerAction.UpdatePlayerPreferences -> updatePlayerPreferences(action.transform)

            is PlayerAction.SetSleepTimer -> setSleepTimer(action.minutes)

            is PlayerAction.AbRepeatClick -> onAbRepeatClick(action.positionMs)
        }
    }

    suspend fun getPlaylistFromUri(uri: Uri): List<Video> = getSortedPlaylistUseCase.invoke(uri)

    private fun showMediaInfo(snapshot: MediaInfo) {
        mediaInfoJob?.cancel()
        stateInternal.update { it.copy(mediaInfo = snapshot) }
        val uri = snapshot.video.uriString
        if (!Uri.parse(uri).isMediaStoreVideo()) return
        mediaInfoJob = viewModelScope.launch {
            val details = try {
                mediaRepository.getMediaInfo(uri = uri)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            } ?: return@launch
            stateInternal.update {
                if (it.mediaInfo !== snapshot) return@update it
                it.copy(
                    mediaInfo = details.copy(
                        videoStream = details.videoStream ?: snapshot.videoStream,
                        // shortcut: keep the longer track list until both sources share track IDs.
                        audioStreams = details.audioStreams
                            .takeIf { it.size >= snapshot.audioStreams.size }
                            ?: snapshot.audioStreams,
                        subtitleStreams = details.subtitleStreams
                            .takeIf { it.size >= snapshot.subtitleStreams.size }
                            ?: snapshot.subtitleStreams,
                    ),
                )
            }
        }
    }

    internal fun onVideoRenamed(uri: Uri, title: String) {
        stateInternal.update {
            it.copy(renamedVideoTitles = it.renamedVideoTitles + (uri to title))
        }
    }

    private fun updateVideoZoom(uri: String, zoom: Float) {
        viewModelScope.launch {
            mediaRepository.updateMediumZoom(
                uri = uri,
                zoom = zoom,
            )
        }
    }

    private fun updatePlayerBrightness(value: Float) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences { it.copy(playerBrightness = value) }
        }
    }

    private fun updateSubtitleOffset(y: Float) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences { it.copy(subtitleOffsetY = y) }
        }
    }

    private fun setSleepTimer(minutes: Int) {
        output.setSleepTimer(minutes)
        val endsAt = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else null
        stateInternal.update {
            it.copy(
                sleepTimerMinutes = minutes.coerceAtLeast(0),
                sleepTimerEndsAt = endsAt,
            )
        }
    }

    // First tap marks A, second marks B and starts looping, third tap stops.
    private fun onAbRepeatClick(positionMs: Long) {
        val loop = stateInternal.value.abLoop
        val next = when {
            loop.startMs == null -> AbLoop(startMs = positionMs)

            loop.endMs == null && positionMs > loop.startMs + MIN_AB_LOOP_MS ->
                AbLoop(
                    startMs = loop.startMs,
                    endMs = positionMs,
                )

            loop.endMs == null -> loop

            else -> AbLoop()
        }
        if (next.endMs != null && next.startMs != null) {
            output.setAbLoop(
                next.startMs,
                next.endMs,
            )
        } else if (loop.endMs != null) {
            output.setAbLoop(
                C.TIME_UNSET,
                C.TIME_UNSET,
            )
        }
        stateInternal.update { it.copy(abLoop = next) }
    }

    private fun updatePlayerPreferences(transform: (PlayerPreferences) -> PlayerPreferences) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences { transform(it) }
        }
    }

    private fun updateVideoContentScale(contentScale: VideoContentScale) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(playerVideoZoom = contentScale)
            }
        }
    }

    private fun setLoopMode(loopMode: LoopMode) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences { it.copy(loopMode = loopMode) }
        }
    }

    private fun toggleTimeDisplay() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(showRemainingTime = !it.showRemainingTime)
            }
        }
    }

    private fun onVideoZoomEvent(event: VideoZoomEvent) {
        when (event) {
            is VideoZoomEvent.ContentScaleChanged -> {
                updateVideoContentScale(event.contentScale)
            }

            is VideoZoomEvent.ZoomChanged -> {
                updateVideoZoom(
                    event.mediaItem.mediaId,
                    event.zoom,
                )
            }
        }
    }

    private fun onSubtitleOptionEvent(event: SubtitleOptionsEvent) {
        when (event) {
            is SubtitleOptionsEvent.DelayChanged -> {
                updateSubtitleDelay(
                    event.mediaItem.mediaId,
                    event.delay,
                )
            }

            is SubtitleOptionsEvent.SpeedChanged -> {
                updateSubtitleSpeed(
                    event.mediaItem.mediaId,
                    event.speed,
                )
            }
        }
    }

    private fun updateSubtitleDelay(uri: String, delay: Long) {
        viewModelScope.launch {
            mediaRepository.updateSubtitleDelay(
                uri = uri,
                delay = delay,
            )
        }
    }

    private fun updateSubtitleSpeed(uri: String, speed: Float) {
        viewModelScope.launch {
            mediaRepository.updateSubtitleSpeed(
                uri = uri,
                speed = speed,
            )
        }
    }
}

@Stable
data class PlayerUiState(
    val playerPreferences: PlayerPreferences = PlayerPreferences(),
    val playWhenReady: Boolean = true,
    val decoderServiceState: DecoderServiceState = DecoderServiceState(),
    // shortcut: titles update only in the player UI until the session supports metadata-only edits.
    val renamedVideoTitles: Map<Uri, String> = emptyMap(),
    val mediaInfo: MediaInfo? = null,
    val sleepTimerMinutes: Int = 0,
    val sleepTimerEndsAt: Long? = null,
    val abLoop: AbLoop = AbLoop(),
)

/** A-B repeat points in milliseconds; looping runs once both are set. */
data class AbLoop(val startMs: Long? = null, val endMs: Long? = null)

private const val MIN_AB_LOOP_MS = 500L

sealed interface PlayerAction {
    data object NavigateUp : PlayerAction
    data object SelectSubtitle : PlayerAction
    data object SelectAudio : PlayerAction
    data object RequestRename : PlayerAction
    data class ShowMediaInfo(val info: MediaInfo) : PlayerAction
    data object DismissMediaInfo : PlayerAction
    data object PlayInBackground : PlayerAction
    data class SetVideoDecoderMode(val mode: DecoderMode) : PlayerAction
    data class SetAudioDecoderMode(val mode: DecoderMode) : PlayerAction
    data object TryDecoderFallback : PlayerAction
    data class UpdateDecoderServiceState(val state: DecoderServiceState) : PlayerAction
    data class UpdatePlayWhenReady(val playWhenReady: Boolean) : PlayerAction
    data class UpdatePlayerBrightness(val value: Float) : PlayerAction
    data class UpdateSubtitleOffset(val y: Float) : PlayerAction
    data class SetLoopMode(val loopMode: LoopMode) : PlayerAction
    data object ToggleTimeDisplay : PlayerAction
    data class OnVideoZoomEvent(val event: VideoZoomEvent) : PlayerAction
    data class OnSubtitleOptionEvent(val event: SubtitleOptionsEvent) : PlayerAction
    data class UpdatePlayerPreferences(val transform: (PlayerPreferences) -> PlayerPreferences) :
        PlayerAction
    data class SetSleepTimer(val minutes: Int) : PlayerAction
    data class AbRepeatClick(val positionMs: Long) : PlayerAction
}
