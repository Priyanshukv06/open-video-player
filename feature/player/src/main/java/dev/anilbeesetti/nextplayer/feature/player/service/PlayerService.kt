package dev.anilbeesetti.nextplayer.feature.player.service

import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.BundleListRetriever
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Player.DISCONTINUITY_REASON_AUTO_TRANSITION
import androidx.media3.common.Player.DISCONTINUITY_REASON_REMOVE
import androidx.media3.common.Player.DISCONTINUITY_REASON_SEEK
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.session.CommandButton
import androidx.media3.session.CommandButton.ICON_UNDEFINED
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import androidx.media3.session.SizeLimitedBitmapLoader
import coil3.ImageLoader
import coil3.request.ImageRequest
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import dev.anilbeesetti.nextplayer.core.common.Logger
import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.common.extensions.getFilenameFromUri
import dev.anilbeesetti.nextplayer.core.common.extensions.getLocalSubtitles
import dev.anilbeesetti.nextplayer.core.common.extensions.getPath
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.media.network.NetworkUri
import dev.anilbeesetti.nextplayer.core.media.network.datasource.NextDataSourceFactory
import dev.anilbeesetti.nextplayer.core.model.LoopMode
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.Resume
import dev.anilbeesetti.nextplayer.core.model.Upscaler
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import dev.anilbeesetti.nextplayer.engine.mpv.MpvConfig
import dev.anilbeesetti.nextplayer.engine.mpv.MpvHwdec
import dev.anilbeesetti.nextplayer.engine.mpv.MpvPlayer
import dev.anilbeesetti.nextplayer.feature.player.PlayerActivity
import dev.anilbeesetti.nextplayer.feature.player.R
import dev.anilbeesetti.nextplayer.feature.player.extensions.abLoopEndMs
import dev.anilbeesetti.nextplayer.feature.player.extensions.abLoopStartMs
import dev.anilbeesetti.nextplayer.feature.player.extensions.addAdditionalSubtitleConfiguration
import dev.anilbeesetti.nextplayer.feature.player.extensions.audioDecoderMode
import dev.anilbeesetti.nextplayer.feature.player.extensions.audioDelayMilliseconds
import dev.anilbeesetti.nextplayer.feature.player.extensions.audioTrackIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.engine
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudio
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudioIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.ffmpegExtraction
import dev.anilbeesetti.nextplayer.feature.player.extensions.getManuallySelectedTrackIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.positionMs
import dev.anilbeesetti.nextplayer.feature.player.extensions.reloadCurrentMediaItem
import dev.anilbeesetti.nextplayer.feature.player.extensions.setExtras
import dev.anilbeesetti.nextplayer.feature.player.extensions.setIsScrubbingModeEnabled
import dev.anilbeesetti.nextplayer.feature.player.extensions.subtitleDelayMilliseconds
import dev.anilbeesetti.nextplayer.feature.player.extensions.subtitleSpeed
import dev.anilbeesetti.nextplayer.feature.player.extensions.subtitleTrackIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.switchTrack
import dev.anilbeesetti.nextplayer.feature.player.extensions.uriToSubtitleConfiguration
import dev.anilbeesetti.nextplayer.feature.player.extensions.videoDecoderMode
import dev.anilbeesetti.nextplayer.feature.player.extensions.videoZoom
import dev.anilbeesetti.nextplayer.feature.player.extensions.withAbLoop
import dev.anilbeesetti.nextplayer.feature.player.extensions.withEngine
import dev.anilbeesetti.nextplayer.feature.player.extensions.withExternalAudio
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderRecoveryStatus
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderTrackType
import dev.anilbeesetti.nextplayer.feature.player.model.playerMode
import dev.anilbeesetti.nextplayer.feature.player.service.engine.AudioDelay
import dev.anilbeesetti.nextplayer.feature.player.service.engine.DelayedAudioRenderersFactory
import dev.anilbeesetti.nextplayer.feature.player.service.engine.EngineExtensions
import dev.anilbeesetti.nextplayer.feature.player.service.engine.MAX_AUDIO_DELAY_MS
import dev.anilbeesetti.nextplayer.feature.player.service.engine.Media3EngineExtensions
import dev.anilbeesetti.nextplayer.feature.player.service.engine.MpvEngineExtensions
import dev.anilbeesetti.nextplayer.feature.player.service.engine.SubtitleLines
import dev.anilbeesetti.nextplayer.feature.player.service.engine.chooseEngine
import dev.anilbeesetti.nextplayer.feature.player.service.engine.isUnsupportedByMedia3
import dev.anilbeesetti.nextplayer.feature.player.service.engine.mpvPassthroughCodecs
import dev.anilbeesetti.nextplayer.feature.player.utils.hasApiPosition
import dev.anilbeesetti.nextplayer.feature.player.utils.isExplicitPlaylistItem
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderManager
import io.github.anilbeesetti.nextlib.mediainfo.MediaInfoBuilder
import java.io.File
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject
import org.koin.core.qualifier.named

@OptIn(UnstableApi::class)
class PlayerService : MediaSessionService() {

    private val serviceScope: CoroutineScope = CoroutineScope(
        context =
            Dispatchers.Main + SupervisorJob(),
    )
    private var sleepTimerJob: Job? = null
    private val audioDelay = AudioDelay()
    private var media3Extensions: Media3EngineExtensions? = null

    /** Extensions of the engine that plays now. */
    private var engineExtensions: EngineExtensions? = null
    private var exoPlayer: ExoPlayer? = null
    private var mpvPlayer: MpvPlayer? = null
    private var httpBridge: MediaHttpBridge? = null

    /** True when the app, not the user, moved the current file to mpv. */
    private var engineSwitchedAutomatically = false
    private var abLoop: Pair<Long, Long>? = null
    private var fileAudioDelayMs = 0L

    /** The extra delay remembered for the connected Bluetooth output. */
    private var deviceAudioDelayMs = 0L
    private var bluetoothOutput: BluetoothOutputTracker? = null
    private var popupWindow: PopupPlayerWindow? = null

    private fun showPopup(): Boolean {
        val player = mediaSession?.player ?: return false
        if (!Settings.canDrawOverlays(this)) return false
        val window = popupWindow ?: PopupPlayerWindow(
            context = this,
            onExpand = {
                // Start the screen while the popup is still visible: Android only lets an app
                // open an activity from the background while one of its windows shows.
                startActivity(
                    Intent(
                        this,
                        PlayerActivity::class.java,
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                hidePopup()
            },
            onClose = {
                hidePopup()
                serviceScope.launch { savePositionAndStopSession() }
            },
        ).also { popupWindow = it }
        window.show(player)
        return true
    }

    private fun hidePopup() {
        popupWindow?.hide()
        popupWindow = null
    }

    /** Each file plays with its own delay plus the one remembered for the Bluetooth output. */
    private fun setFileAudioDelay(delayMs: Long) {
        fileAudioDelayMs = delayMs
        refreshDeviceAudioDelay()
    }

    private fun refreshDeviceAudioDelay() {
        deviceAudioDelayMs = bluetoothOutput?.deviceName
            ?.let { playerPreferences.bluetoothAudioDelays[it] }
            ?: 0L
        applyAudioDelay()
    }

    private fun applyAudioDelay() {
        engineExtensions?.audioDelayMs = fileAudioDelayMs + deviceAudioDelayMs
    }

    /** Pauses playback after [minutes]; zero or less cancels the timer. Lives in the service so it
     * also stops background playback. */
    private fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = if (minutes <= 0) {
            null
        } else {
            serviceScope.launch {
                delay(minutes.minutes)
                mediaSession?.player?.pause()
            }
        }
    }

    /** Loops the current video between [startMs] and [endMs]; unset values clear the loop. */
    private fun setAbLoop(startMs: Long, endMs: Long) {
        val valid = startMs != C.TIME_UNSET && endMs != C.TIME_UNSET && endMs > startMs
        engineExtensions?.setAbLoop(
            startMs = if (valid) startMs else C.TIME_UNSET,
            endMs = if (valid) endMs else C.TIME_UNSET,
        )
        abLoop = if (valid) startMs to endMs else null
        publishPlaybackState()
    }

    private val activeEngine: PlaybackEngine
        get() = if (mediaSession?.player is MpvPlayer) PlaybackEngine.MPV else PlaybackEngine.MEDIA3

    /** The user's per-file or global engine choice, or null when the app may pick. */
    private fun forcedEngine(item: MediaItem): PlaybackEngine? =
        item.mediaMetadata.engine?.takeIf { it != PlaybackEngine.AUTO }
            ?: playerPreferences.playbackEngine.takeIf { it != PlaybackEngine.AUTO }

    private fun engineFor(item: MediaItem): PlaybackEngine = chooseEngine(
        fileNames = listOfNotNull(
            item.mediaMetadata.title?.toString(),
            item.localConfiguration?.uri?.lastPathSegment,
        ),
        subtitleNames = item.localConfiguration?.subtitleConfigurations.orEmpty().flatMap {
            listOfNotNull(
                it.label,
                it.uri.lastPathSegment,
            )
        },
        fileEngine = item.mediaMetadata.engine,
        defaultEngine = playerPreferences.playbackEngine,
    )

    private fun createMpvPlayer(): MpvPlayer? = runCatching {
        MpvPlayer(
            context = this,
            config = MpvConfig(
                preferredAudioLanguage = playerPreferences.preferredAudioLanguage,
                preferredSubtitleLanguage = playerPreferences.preferredSubtitleLanguage,
                handleAudioFocus = playerPreferences.requireAudioFocus,
                pauseOnHeadsetDisconnect = playerPreferences.pauseOnHeadsetDisconnect,
                resolveUrl = { uri ->
                    if (NetworkUri.isNetworkUri(uri)) {
                        (httpBridge ?: MediaHttpBridge(dataSourceFactory).also { httpBridge = it })
                            .urlFor(uri)
                    } else {
                        null
                    }
                },
            ),
        ).also { player ->
            player.pauseAtEndOfMediaItems = !playerPreferences.autoplay
            player.onHwdecChanged = { publishDecoderState() }
            mpvPlayer = player
        }
    }.onFailure {
        Log.e(
            ENGINE_LOG_TAG,
            "mpv failed to start",
            it,
        )
    }.getOrNull()

    /**
     * Makes [engine] the session's player. With [transfer], the queue, position and play state
     * move across, so the current file reopens where it was; [pin] also keeps the current file on
     * [engine] for the rest of the session.
     */
    private fun switchEngine(
        engine: PlaybackEngine,
        transfer: Boolean,
        pin: Boolean = false,
    ): Boolean = runCatching {
        switchEngineOrThrow(
            engine,
            transfer,
            pin,
        )
    }.onFailure {
        Log.e(
            ENGINE_LOG_TAG,
            "could not switch to $engine",
            it,
        )
    }.getOrDefault(false)

    private fun switchEngineOrThrow(
        engine: PlaybackEngine,
        transfer: Boolean,
        pin: Boolean,
    ): Boolean {
        val session = mediaSession ?: return false
        val from = session.player
        val to: Player = when (engine) {
            PlaybackEngine.MPV -> mpvPlayer ?: createMpvPlayer() ?: return false
            else -> exoPlayer ?: return false
        }
        if (from === to) return true
        val gain = engineExtensions?.volumeGainMb ?: 0
        if (transfer && from.mediaItemCount > 0) {
            val index = from.currentMediaItemIndex
            val position = from.currentPosition
            val items = List(from.mediaItemCount) { from.getMediaItemAt(it) }.toMutableList()
            items[index] = items[index].copy(positionMs = position).let {
                if (pin) it.withEngine(engine) else it
            }
            to.setMediaItems(
                items,
                index,
                position,
            )
            to.repeatMode = from.repeatMode
            to.shuffleModeEnabled = from.shuffleModeEnabled
            to.playbackParameters = from.playbackParameters
            to.volume = from.volume
            to.playWhenReady = from.playWhenReady
            to.prepare()
        }
        from.removeListener(playbackStateListener)
        session.player = to
        popupWindow?.attach(to)
        to.addListener(playbackStateListener)
        engineExtensions = if (to is MpvPlayer) MpvEngineExtensions(to) else media3Extensions
        engineExtensions?.volumeGainMb = gain
        applyAudioDelay()
        engineExtensions?.setVideoAdjustments(playerPreferences.videoAdjustments)
        engineExtensions?.setAudioEffects(playerPreferences.audioEffects)
        engineExtensions?.setSubtitleLayout(
            offsetY = playerPreferences.subtitleOffsetY,
            textSize = playerPreferences.subtitleTextSize,
        )
        if (from is MpvPlayer) {
            from.release()
            mpvPlayer = null
        } else {
            from.stop()
            from.clearMediaItems()
            from.clearVideoSurface()
        }
        if (transfer) to.currentMediaItem?.let(::applyItemSettings)
        decoderRecoveryManager.onMediaItemChanged(audioMode = DecoderMode.AUTO)
        publishPlaybackState()
        publishDecoderState()
        Log.i(
            ENGINE_LOG_TAG,
            "now playing on $engine",
        )
        return true
    }

    /** Media3 can't play the current file, so it reopens on mpv at the same position. */
    private fun fallBackToMpv() {
        serviceScope.launch {
            if (activeEngine == PlaybackEngine.MPV) return@launch
            engineSwitchedAutomatically = switchEngine(
                PlaybackEngine.MPV,
                transfer = true,
                pin = true,
            )
            publishPlaybackState()
        }
    }

    /** Copies the bundled shaders out of the APK once, then applies the chosen set. */
    private fun applyUpscaler(player: MpvPlayer, upscaler: Upscaler) {
        serviceScope.launch {
            val paths = withContext(Dispatchers.IO) {
                upscaler.shaderAssets.map { asset ->
                    File(
                        filesDir,
                        asset,
                    ).also { file ->
                        if (!file.exists()) {
                            file.parentFile?.mkdirs()
                            assets.open(asset).use { input ->
                                file.outputStream().use { input.copyTo(it) }
                            }
                        }
                    }.path
                }
            }
            if (mpvPlayer === player) player.setShaders(paths)
        }
    }

    /** Delays and the A-B loop of [item], applied to the engine that plays it. */
    private fun applyItemSettings(item: MediaItem) {
        val metadata = item.mediaMetadata
        (mediaSession?.player as? MpvPlayer)?.let { mpv ->
            mpv.setHwdec((metadata.videoDecoderMode ?: DecoderMode.AUTO).mpvHwdec())
            mpv.setAudioPassthrough(
                if (playerPreferences.audioPassthrough) mpvPassthroughCodecs(this) else emptyList(),
            )
            applyUpscaler(
                mpv,
                playerPreferences.upscaler,
            )
        }
        engineExtensions?.run {
            subtitleDelayMs = metadata.subtitleDelayMilliseconds ?: 0L
            subtitleSpeed = metadata.subtitleSpeed ?: 1f
            setFileAudioDelay(metadata.audioDelayMilliseconds ?: 0L)
        }
        setAbLoop(
            startMs = metadata.abLoopStartMs ?: C.TIME_UNSET,
            endMs = metadata.abLoopEndMs ?: C.TIME_UNSET,
        )
    }

    /** Remembers the user's A-B points for the current file. */
    private fun saveAbLoop() {
        val player = mediaSession?.player ?: return
        val item = player.currentMediaItem ?: return
        val loop = abLoop
        // Only extras change, so the player keeps playing without a media item transition.
        player.replaceMediaItem(
            player.currentMediaItemIndex,
            item.withAbLoop(
                startMs = loop?.first,
                endMs = loop?.second,
            ),
        )
        applicationScope.launch {
            mediaRepository.updateAbLoop(
                uri = item.mediaId,
                startMs = loop?.first,
                endMs = loop?.second,
            )
        }
    }

    /** Remembers a decoder the user picked for the current file. */
    private fun saveDecoderMode(trackType: DecoderTrackType, mode: DecoderMode) {
        val uri = mediaSession?.player?.currentMediaItem?.mediaId ?: return
        val value = mode.takeIf { it != DecoderMode.AUTO }?.name
        applicationScope.launch {
            when (trackType) {
                DecoderTrackType.VIDEO -> mediaRepository.updateVideoDecoderMode(
                    uri = uri,
                    mode = value,
                )

                DecoderTrackType.AUDIO -> mediaRepository.updateAudioDecoderMode(
                    uri = uri,
                    mode = value,
                )
            }
        }
    }

    /** Publishes the engine and A-B loop so the player screen can mirror them. */
    private fun publishPlaybackState() {
        val session = mediaSession ?: return
        val loop = abLoop
        session.sessionExtras = Bundle(session.sessionExtras).apply {
            putString(
                CustomCommands.ENGINE_KEY,
                engineExtensions?.engine?.name,
            )
            putBoolean(
                CustomCommands.ENGINE_SWITCHED_AUTOMATICALLY_KEY,
                engineSwitchedAutomatically,
            )
            putString(
                CustomCommands.ENGINE_CHOICE_KEY,
                session.player.currentMediaItem?.mediaMetadata?.engine
                    ?.takeIf { !engineSwitchedAutomatically }?.name,
            )
            putLong(
                CustomCommands.AB_LOOP_START_KEY,
                loop?.first ?: C.TIME_UNSET,
            )
            putLong(
                CustomCommands.AB_LOOP_END_KEY,
                loop?.second ?: C.TIME_UNSET,
            )
        }
    }
    private val applicationScope: CoroutineScope by inject(named(DiQualifiers.APPLICATION_SCOPE))
    private var mediaSession: MediaSession? = null
    private var artworkLoadJob: Job? = null

    private val preferencesRepository: PreferencesRepository by inject()

    private val dataSourceFactory: NextDataSourceFactory by inject()

    private val mediaRepository: MediaRepository by inject()

    private val imageLoader: ImageLoader by inject()

    private val playerPreferences: PlayerPreferences
        get() = preferencesRepository.playerPreferences.value

    private val customCommands = CustomCommands.asSessionCommands()

    private var isMediaItemReady = false
    private var pendingSourceReloadId: String? = null
    private var playbackRequestGeneration = 0L
    private var pendingMediaItemsRequest:
        ListenableFuture<MediaSession.MediaItemsWithStartPosition>? = null
    private var pendingAudioSelection: Pair<String, Uri>? = null

    private lateinit var decoderManager: DecoderManager
    private lateinit var trackSelector: DefaultTrackSelector
    private val decoderRecoveryManager = DecoderRecoveryManager()
    private var activeAudioMode: DecoderMode? = null
    private var videoDecoderSelectionTimeMs: Long? = null
    private var ffmpegReaderFailed = false

    private val decoderAnalyticsListener = object : AnalyticsListener {
        override fun onEvents(player: Player, events: AnalyticsListener.Events) {
            publishDecoderState()
        }

        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            Logger.logInfo(
                tag = DECODER_LOG_TAG,
                message = "Video decoder initialized with requested=${decoderManager.videoMode} " +
                    "as ${decoderManager.activeVideoMode}: $decoderName",
            )
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            activeAudioMode = decoderName.audioDecoderMode()
            Logger.logInfo(
                tag = DECODER_LOG_TAG,
                message = "Audio decoder initialized with requested=${decoderManager.audioMode} " +
                    "as $activeAudioMode: $decoderName",
            )
            decoderRecoveryManager.onDecoderInitialized(DecoderTrackType.AUDIO)
        }

        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) {
            if (decoderReuseEvaluation != null &&
                decoderReuseEvaluation.result != DecoderReuseEvaluation.REUSE_RESULT_NO
            ) {
                activeAudioMode = decoderReuseEvaluation.decoderName.audioDecoderMode()
            }
        }

        override fun onAudioDisabled(
            eventTime: AnalyticsListener.EventTime,
            decoderCounters: DecoderCounters,
        ) {
            activeAudioMode = null
        }

        override fun onTracksChanged(eventTime: AnalyticsListener.EventTime, tracks: Tracks) {
            val videoTracks = tracks.groups
                .filter { it.type == C.TRACK_TYPE_VIDEO }
                .joinToString { group ->
                    val mimeType = group.mediaTrackGroup.getFormat(0).sampleMimeType
                    "$mimeType(supported=${group.isSupported(true)}, selected=${group.isSelected})"
                }
            Logger.logInfo(
                tag = DECODER_LOG_TAG,
                message = "Video tracks: ${videoTracks.ifEmpty { "none" }}, " +
                    "unmapped=${trackSelector.unmappedTrackCount(C.TRACK_TYPE_VIDEO)}",
            )
        }

        override fun onRenderedFirstFrame(
            eventTime: AnalyticsListener.EventTime,
            output: Any,
            renderTimeMs: Long,
        ) {
            Logger.logInfo(
                tag = DECODER_LOG_TAG,
                message = "Rendered first frame with video=${decoderManager.activeVideoMode}",
            )
            val player = mediaSession?.player ?: return
            val mode = player.currentMediaItem?.videoDecoderBackend ?: return
            val activeMode = decoderManager.activeVideoMode?.playerMode()
            if (eventTime.timeline == player.currentTimeline &&
                eventTime.windowIndex == player.currentMediaItemIndex &&
                renderTimeMs >= (videoDecoderSelectionTimeMs ?: 0L) &&
                (activeMode == DecoderMode.FFMPEG) == (mode == DecoderMode.FFMPEG)
            ) {
                decoderRecoveryManager.onVideoReady(mode)
            }
        }

        override fun onPlayerError(
            eventTime: AnalyticsListener.EventTime,
            error: PlaybackException,
        ) {
            Logger.logError(
                tag = DECODER_LOG_TAG,
                message = "Player error with requestedVideo=${decoderManager.videoMode}, " +
                    "activeVideo=${decoderManager.activeVideoMode}, " +
                    "requestedAudio=${decoderManager.audioMode}, " +
                    "activeAudio=$activeAudioMode: ${error.message}",
            )
        }
    }

    private val playbackStateListener = object : Player.Listener {
        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            val player = mediaSession?.player ?: return
            // Autoplay controls the implicit folder queue; explicitly chosen playlists play in full.
            val pause = !playerPreferences.autoplay &&
                player.currentMediaItem?.isExplicitPlaylistItem != true
            when (player) {
                is ExoPlayer -> player.pauseAtEndOfMediaItems = pause
                is MpvPlayer -> player.pauseAtEndOfMediaItems = pause
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            super.onMediaItemTransition(
                mediaItem,
                reason,
            )
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) return
            // Files that need mpv move there; files pinned to Media3 move back. Others stay put.
            mediaItem?.let { item ->
                val target = engineFor(item)
                val move = when (target) {
                    PlaybackEngine.MPV -> activeEngine != PlaybackEngine.MPV

                    else ->
                        activeEngine == PlaybackEngine.MPV &&
                            forcedEngine(item) == PlaybackEngine.MEDIA3
                }
                if (move) {
                    serviceScope.launch {
                        engineSwitchedAutomatically = false
                        switchEngine(
                            target,
                            transfer = true,
                        )
                    }
                    return
                }
            }
            // Each file gets its own remembered loop, or none.
            setAbLoop(
                startMs = mediaItem?.mediaMetadata?.abLoopStartMs ?: C.TIME_UNSET,
                endMs = mediaItem?.mediaMetadata?.abLoopEndMs ?: C.TIME_UNSET,
            )
            val sourceReload =
                mediaItem?.mediaId == pendingSourceReloadId && pendingSourceReloadId != null
            if (sourceReload) {
                pendingSourceReloadId = null
            } else {
                decoderRecoveryManager.onMediaItemChanged(
                    audioMode = mediaItem?.mediaMetadata?.audioDecoderMode ?: DecoderMode.AUTO,
                )
                videoDecoderSelectionTimeMs = null
                ffmpegReaderFailed = false
            }
            restoreDecoderChoices(mediaItem)
            isMediaItemReady = false
            loadArtworkForCurrentMediaItem()
            mediaItem?.mediaMetadata?.let { metadata ->
                engineExtensions?.run {
                    subtitleDelayMs = metadata.subtitleDelayMilliseconds ?: 0L
                    subtitleSpeed = metadata.subtitleSpeed ?: 1f
                    setFileAudioDelay(metadata.audioDelayMilliseconds ?: 0L)
                }

                metadata.positionMs?.takeIf {
                    mediaItem.hasApiPosition ||
                        playerPreferences.resume == Resume.YES
                }?.let {
                    mediaSession?.player?.seekTo(it)
                }
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            super.onPositionDiscontinuity(
                oldPosition,
                newPosition,
                reason,
            )
            val oldMediaItem = oldPosition.mediaItem ?: return

            when (reason) {
                DISCONTINUITY_REASON_SEEK,
                DISCONTINUITY_REASON_AUTO_TRANSITION,
                -> {
                    if (newPosition.mediaItem == null || oldMediaItem == newPosition.mediaItem) {
                        return
                    }

                    val updatedPosition =
                        oldPosition.positionMs.takeIf { reason == DISCONTINUITY_REASON_SEEK }
                            ?: C.TIME_UNSET
                    mediaSession?.player?.replaceMediaItem(
                        oldPosition.mediaItemIndex,
                        oldMediaItem.copy(positionMs = updatedPosition),
                    )
                    serviceScope.launch {
                        mediaRepository.updateMediumPosition(
                            uri = oldMediaItem.mediaId,
                            position = updatedPosition,
                        )
                    }
                }

                DISCONTINUITY_REASON_REMOVE -> {
                    serviceScope.launch {
                        val durationMs = oldMediaItem.mediaMetadata.durationMs
                        val isAtEnd =
                            durationMs != null && oldPosition.positionMs >= durationMs - 1000
                        mediaRepository.updateMediumPosition(
                            uri = oldMediaItem.mediaId,
                            position = if (isAtEnd) C.TIME_UNSET else oldPosition.positionMs,
                        )
                    }
                }

                else -> return
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            super.onTracksChanged(tracks)
            serviceScope.launch {
                mediaSession?.player?.currentTracks?.let(block = ::handleUnsupportedTracks)
            }
            if (!isMediaItemReady && tracks.groups.isNotEmpty()) {
                isMediaItemReady = true

                val player = mediaSession?.player ?: return
                val pending = pendingAudioSelection
                pendingAudioSelection = null
                if (pending != null && pending.first == player.currentMediaItem?.mediaId) {
                    val audioIndex =
                        player.currentMediaItem?.mediaMetadata?.externalAudio.orEmpty().indexOf(
                            pending.second,
                        )
                    val trackIndex = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                        .indexOfFirst { it.mediaTrackGroup.externalAudioIndex == audioIndex }
                    if (audioIndex >= 0 && trackIndex >= 0) {
                        player.switchTrack(
                            C.TRACK_TYPE_AUDIO,
                            trackIndex = trackIndex,
                        )
                    }
                }
                if (!playerPreferences.rememberSelections) return
                mediaSession?.player?.mediaMetadata?.audioTrackIndex?.takeIf {
                    pending == null
                }?.let {
                    mediaSession?.player?.switchTrack(
                        C.TRACK_TYPE_AUDIO,
                        trackIndex = it,
                    )
                }
                mediaSession?.player?.mediaMetadata?.subtitleTrackIndex?.let {
                    mediaSession?.player?.switchTrack(
                        C.TRACK_TYPE_TEXT,
                        trackIndex = it,
                    )
                }
            }
        }

        override fun onTrackSelectionParametersChanged(parameters: TrackSelectionParameters) {
            super.onTrackSelectionParametersChanged(parameters)
            val player = mediaSession?.player ?: return
            val currentMediaItem = player.currentMediaItem ?: return

            val audioTrackIndex = player.getManuallySelectedTrackIndex(C.TRACK_TYPE_AUDIO)
            val subtitleTrackIndex = player.getManuallySelectedTrackIndex(C.TRACK_TYPE_TEXT)

            if (audioTrackIndex != null) {
                serviceScope.launch {
                    mediaRepository.updateMediumAudioTrack(
                        uri = currentMediaItem.mediaId,
                        audioTrackIndex = audioTrackIndex,
                    )
                }
            }

            if (subtitleTrackIndex != null) {
                serviceScope.launch {
                    mediaRepository.updateMediumSubtitleTrack(
                        uri = currentMediaItem.mediaId,
                        subtitleTrackIndex = subtitleTrackIndex,
                    )
                }
            }

            player.replaceMediaItem(
                player.currentMediaItemIndex,
                currentMediaItem.copy(
                    audioTrackIndex = audioTrackIndex,
                    subtitleTrackIndex = subtitleTrackIndex,
                ),
            )
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            super.onPlaybackStateChanged(playbackState)

            val player = mediaSession?.player
            val shouldResetTrackSelectionParameters = playbackState == Player.STATE_ENDED ||
                (
                    playbackState == Player.STATE_IDLE &&
                        player?.mediaItemCount == 0
                    )
            if (playbackState == Player.STATE_READY) {
                decoderRecoveryManager.onDecoderInitialized(DecoderTrackType.VIDEO)
            }
            if (shouldResetTrackSelectionParameters) {
                mediaSession?.player?.trackSelectionParameters = TrackSelectionParameters.DEFAULT
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val item = mediaSession?.player?.currentMediaItem
            val primaryParserError = item != null &&
                item.copy(videoDecoderMode = DecoderMode.HW_PLUS).usesFfmpegExtractor &&
                item.hasPrimaryParserError(error)
            val trackType = when {
                error.isDecoderFailure -> error.decoderTrackType()
                primaryParserError -> DecoderTrackType.VIDEO
                else -> null
            }
            val rejectedFfmpegReader = primaryParserError && item?.usesFfmpegExtractor == true
            if (rejectedFfmpegReader) ffmpegReaderFailed = true
            if (trackType == null) {
                // Media3 has no other reader or decoder to try; mpv's FFmpeg may still read it.
                if (activeEngine == PlaybackEngine.MEDIA3 && item != null &&
                    error.isUnsupportedByMedia3 && forcedEngine(item) == null
                ) {
                    fallBackToMpv()
                    return
                }
                decoderRecoveryManager.onNonDecoderError()
                publishDecoderState()
                return
            }
            handleDecoderFailure(
                trackType = trackType,
                retrySoftwareReader =
                    rejectedFfmpegReader && item?.videoDecoderBackend == DecoderMode.FFMPEG,
                initializing =
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                        !isMediaItemReady,
            )
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            super.onPlayWhenReadyChanged(
                playWhenReady,
                reason,
            )

            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                if (mediaSession?.player?.repeatMode != Player.REPEAT_MODE_OFF) {
                    mediaSession?.player?.seekTo(0)
                    mediaSession?.player?.play()
                    return
                }
                mediaSession?.run {
                    player.clearMediaItems()
                    player.stop()
                }
                hidePopup()
                stopSelf()
            }
        }

        override fun onEvents(player: Player, events: Player.Events) {
            // Consecutive items can reuse the renderer without another first-frame callback.
            if (player.playbackState != Player.STATE_READY ||
                !events.containsAny(
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_PLAYBACK_STATE_CHANGED,
                )
            ) {
                return
            }
            val currentMediaItem = player.currentMediaItem ?: return
            val duration = player.duration.validDurationOrNull()
            // Update the media metadata duration so that it will be used later in position discontinuity handling
            player.replaceMediaItem(
                player.currentMediaItemIndex,
                currentMediaItem.copy(durationMs = duration ?: 0),
            )

            serviceScope.launch {
                mediaRepository.updateMediumLastPlayedTime(
                    uri = currentMediaItem.mediaId,
                    lastPlayedTime = System.currentTimeMillis(),
                    duration = duration,
                )
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            super.onIsPlayingChanged(isPlaying)
            mediaSession?.run {
                serviceScope.launch {
                    mediaRepository.updateMediumPosition(
                        uri = player.currentMediaItem?.mediaId ?: return@launch,
                        position = player.currentPosition,
                    )
                }
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            super.onRepeatModeChanged(repeatMode)
            serviceScope.launch {
                preferencesRepository.updatePlayerPreferences {
                    it.copy(
                        loopMode = when (repeatMode) {
                            Player.REPEAT_MODE_OFF -> LoopMode.OFF
                            Player.REPEAT_MODE_ONE -> LoopMode.ONE
                            Player.REPEAT_MODE_ALL -> LoopMode.ALL
                            else -> LoopMode.OFF
                        },
                    )
                }
            }
        }
    }

    private val mediaSessionCallback = object : MediaSession.Callback {
        override fun onDisconnected(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ) {
            // The player screen may clear the video surface on its way out, after the popup set
            // its own; the popup puts its surface back once that screen has gone.
            popupWindow?.reattachSurface()
        }

        override fun onPostConnect(session: MediaSession, controller: MediaSession.ControllerInfo) {
            // The player screen is back, so its own video surface takes over from the popup.
            if (controller.packageName == packageName &&
                !session.isMediaNotificationController(controller)
            ) {
                hidePopup()
            }
        }

        override fun onConnectAsync(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.ConnectionResult> = Futures.immediateFuture(
            MediaSession.ConnectionResult.accept(
                MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .addSessionCommands(customCommands)
                    .build(),
                MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS,
            ),
        )

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            cancelPendingMediaItems()
            playbackRequestGeneration++
            val request = serviceScope.future {
                val updatedMediaItems = withContext(Dispatchers.Default) {
                    updatedMediaItemsWithMetadata(mediaItems = mediaItems)
                }
                // The session applies the items to whichever player it has once this returns.
                updatedMediaItems.getOrNull(startIndex.coerceAtLeast(0))?.let { item ->
                    engineSwitchedAutomatically = false
                    switchEngine(
                        engineFor(item),
                        transfer = false,
                    )
                }
                MediaSession.MediaItemsWithStartPosition(
                    updatedMediaItems,
                    startIndex,
                    startPositionMs,
                )
            }
            pendingMediaItemsRequest = request
            request.addListener(
                {
                    if (pendingMediaItemsRequest === request) pendingMediaItemsRequest = null
                },
                MoreExecutors.directExecutor(),
            )
            return request
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = serviceScope.future(Dispatchers.Default) {
            val updatedMediaItems = updatedMediaItemsWithMetadata(mediaItems = mediaItems)
            return@future updatedMediaItems.toMutableList()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> = serviceScope.future {
            val command = CustomCommands.fromSessionCommand(sessionCommand = customCommand)
                ?: return@future SessionResult(SessionError.ERROR_BAD_VALUE)

            when (command) {
                CustomCommands.ADD_SUBTITLE_TRACK -> {
                    val subtitleUri = args.getString(CustomCommands.SUBTITLE_TRACK_URI_KEY)?.toUri()
                        ?: return@future SessionResult(SessionError.ERROR_BAD_VALUE)

                    val newSubConfiguration = uriToSubtitleConfiguration(
                        uri = subtitleUri,
                        subtitleEncoding = playerPreferences.subtitleTextEncoding,
                    )
                    mediaSession?.player?.let { player ->
                        val currentMediaItem = player.currentMediaItem ?: return@let
                        val textTracks = player.currentTracks.groups.filter {
                            it.type == C.TRACK_TYPE_TEXT && it.isSupported
                        }

                        mediaRepository.updateMediumPosition(
                            uri = currentMediaItem.mediaId,
                            position = player.currentPosition,
                        )
                        mediaRepository.updateMediumSubtitleTrack(
                            uri = currentMediaItem.mediaId,
                            subtitleTrackIndex = textTracks.size,
                        )
                        mediaRepository.addExternalSubtitleToMedium(
                            uri = currentMediaItem.mediaId,
                            subtitleUri = subtitleUri,
                        )
                        player.addAdditionalSubtitleConfiguration(subtitle = newSubConfiguration)
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.ADD_AUDIO_TRACK -> {
                    val uri = args.getString(CustomCommands.AUDIO_TRACK_URI_KEY)?.toUri()
                        ?.takeIf {
                            it.scheme == ContentResolver.SCHEME_CONTENT ||
                                it.scheme == ContentResolver.SCHEME_FILE
                        }
                        ?: return@future SessionResult(SessionError.ERROR_BAD_VALUE)
                    val player = session.player
                    val mediaItem = player.currentMediaItem
                        ?: return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    val hasAudio = withContext(Dispatchers.IO) {
                        runCatching {
                            contentResolver.openFileDescriptor(
                                uri,
                                "r",
                            )?.use { descriptor ->
                                MediaInfoBuilder().from(
                                    descriptor = descriptor,
                                ).build()?.let { info ->
                                    try {
                                        info.audioStreams.isNotEmpty()
                                    } finally {
                                        info.release()
                                    }
                                }
                            } == true
                        }.getOrDefault(defaultValue = false)
                    }
                    if (!hasAudio) return@future SessionResult(SessionError.ERROR_BAD_VALUE)
                    if (player.currentMediaItem?.mediaId != mediaItem.mediaId) {
                        return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    }
                    mediaRepository.addExternalAudioToMedium(
                        mediaItem.mediaId,
                        audioUri = uri,
                    )
                    val currentItem =
                        player.currentMediaItem?.takeIf { it.mediaId == mediaItem.mediaId }
                            ?: return@future SessionResult(SessionError.ERROR_INVALID_STATE)
                    val audio = (currentItem.mediaMetadata.externalAudio + uri).distinct()
                    pendingAudioSelection = currentItem.mediaId to uri
                    val updatedItem = currentItem.withExternalAudio(
                        uris = audio,
                    ).copy(positionMs = player.currentPosition)
                    val index = player.currentMediaItemIndex
                    player.addMediaItem(
                        index + 1,
                        updatedItem,
                    )
                    player.seekTo(
                        index + 1,
                        player.currentPosition,
                    )
                    player.removeMediaItem(index)
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_SKIP_SILENCE_ENABLED -> {
                    val enabled = args.getBoolean(CustomCommands.SKIP_SILENCE_ENABLED_KEY)
                    engineExtensions?.skipSilenceEnabled = enabled
                    mediaSession?.sessionExtras =
                        Bundle(mediaSession?.sessionExtras ?: Bundle.EMPTY).apply {
                            putBoolean(
                                CustomCommands.SKIP_SILENCE_ENABLED_KEY,
                                enabled,
                            )
                        }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.GET_SKIP_SILENCE_ENABLED -> {
                    val enabled = engineExtensions?.skipSilenceEnabled ?: false
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putBoolean(
                                CustomCommands.SKIP_SILENCE_ENABLED_KEY,
                                enabled,
                            )
                        },
                    )
                }

                CustomCommands.SET_IS_SCRUBBING_MODE_ENABLED -> {
                    val enabled = args.getBoolean(CustomCommands.IS_SCRUBBING_MODE_ENABLED_KEY)
                    mediaSession?.player?.setIsScrubbingModeEnabled(enabled = enabled)
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.IS_LOUDNESS_GAIN_SUPPORTED -> {
                    val isSupported = engineExtensions?.isVolumeGainSupported == true
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putBoolean(
                                CustomCommands.IS_LOUDNESS_GAIN_SUPPORTED_KEY,
                                isSupported,
                            )
                        },
                    )
                }

                CustomCommands.SET_LOUDNESS_GAIN -> {
                    val gain = args.getInt(
                        CustomCommands.LOUDNESS_GAIN_KEY,
                        0,
                    )
                    engineExtensions?.volumeGainMb = gain
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.GET_LOUDNESS_GAIN -> {
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putInt(
                                CustomCommands.LOUDNESS_GAIN_KEY,
                                engineExtensions?.volumeGainMb ?: 0,
                            )
                        },
                    )
                }

                CustomCommands.SET_VIDEO_DECODER_MODE -> {
                    val mode = args.decoderMode(CustomCommands.VIDEO_DECODER_MODE_KEY)
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE)
                    (mediaSession?.player as? MpvPlayer)?.let { mpv ->
                        mpv.setHwdec(mode.mpvHwdec())
                        saveDecoderMode(
                            DecoderTrackType.VIDEO,
                            mode = mode,
                        )
                        return@future SessionResult(SessionResult.RESULT_SUCCESS)
                    }
                    val player = mediaSession?.player as? ExoPlayer
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    decoderRecoveryManager.onUserSelection(
                        DecoderTrackType.VIDEO,
                        mode = mode,
                        effectiveMode = player.currentMediaItem?.withVideoDecoder(
                            mode,
                            useFfmpegForSoftware = !ffmpegReaderFailed,
                        )?.videoDecoderBackend ?: mode,
                    )
                    videoDecoderSelectionTimeMs = SystemClock.elapsedRealtime()
                    selectDecoder(
                        DecoderTrackType.VIDEO,
                        mode = mode,
                    )
                    saveDecoderMode(
                        DecoderTrackType.VIDEO,
                        mode = mode,
                    )
                    serviceScope.launch {
                        handleUnsupportedTrack(
                            player.currentTracks,
                            DecoderTrackType.VIDEO,
                        )
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_AUDIO_DECODER_MODE -> {
                    val mode = args.decoderMode(CustomCommands.AUDIO_DECODER_MODE_KEY)
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE)
                    // mpv decodes audio with its own FFmpeg build; there is nothing to switch.
                    if (mediaSession?.player is MpvPlayer) {
                        return@future SessionResult(SessionResult.RESULT_SUCCESS)
                    }
                    val player = mediaSession?.player as? ExoPlayer
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    decoderRecoveryManager.onUserSelection(
                        DecoderTrackType.AUDIO,
                        mode = mode,
                    )
                    selectDecoder(
                        DecoderTrackType.AUDIO,
                        mode = mode,
                    )
                    saveDecoderMode(
                        DecoderTrackType.AUDIO,
                        mode = mode,
                    )
                    serviceScope.launch {
                        handleUnsupportedTrack(
                            player.currentTracks,
                            DecoderTrackType.AUDIO,
                        )
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.TRY_DECODER_FALLBACK -> {
                    val retry = decoderRecoveryManager.confirmFallback()
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    if (!retryDecoderWith(retry)) {
                        return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.GET_SUBTITLE_DELAY -> {
                    val subtitleDelay = engineExtensions?.subtitleDelayMs ?: 0L
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putLong(
                                CustomCommands.SUBTITLE_DELAY_KEY,
                                subtitleDelay,
                            )
                        },
                    )
                }

                CustomCommands.SET_SUBTITLE_DELAY -> {
                    val subtitleDelay = args.getLong(CustomCommands.SUBTITLE_DELAY_KEY)
                    engineExtensions?.subtitleDelayMs = subtitleDelay
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.GET_SUBTITLE_SPEED -> {
                    val subtitleSpeed = engineExtensions?.subtitleSpeed ?: 1f
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putFloat(
                                CustomCommands.SUBTITLE_SPEED_KEY,
                                subtitleSpeed,
                            )
                        },
                    )
                }

                CustomCommands.SET_SUBTITLE_SPEED -> {
                    val subtitleSpeed = args.getFloat(CustomCommands.SUBTITLE_SPEED_KEY)
                    engineExtensions?.subtitleSpeed = subtitleSpeed
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.GET_AUDIO_DELAY -> {
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putLong(
                                CustomCommands.AUDIO_DELAY_KEY,
                                fileAudioDelayMs,
                            )
                            putString(
                                CustomCommands.AUDIO_DEVICE_NAME_KEY,
                                bluetoothOutput?.deviceName,
                            )
                            putLong(
                                CustomCommands.DEVICE_AUDIO_DELAY_KEY,
                                deviceAudioDelayMs,
                            )
                        },
                    )
                }

                CustomCommands.SET_AUDIO_DELAY -> {
                    setFileAudioDelay(
                        args.getLong(CustomCommands.AUDIO_DELAY_KEY)
                            .coerceIn(-MAX_AUDIO_DELAY_MS..MAX_AUDIO_DELAY_MS),
                    )
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_DEVICE_AUDIO_DELAY -> {
                    val device = bluetoothOutput?.deviceName
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    val delay = args.getLong(CustomCommands.DEVICE_AUDIO_DELAY_KEY)
                        .coerceIn(-MAX_AUDIO_DELAY_MS..MAX_AUDIO_DELAY_MS)
                    deviceAudioDelayMs = delay
                    applyAudioDelay()
                    preferencesRepository.updatePlayerPreferences {
                        it.copy(bluetoothAudioDelays = it.bluetoothAudioDelays + (device to delay))
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_ENGINE -> {
                    val engine = args.getString(CustomCommands.ENGINE_KEY)
                        ?.let { value -> PlaybackEngine.entries.find { it.name == value } }
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE)
                    val player = mediaSession?.player
                    val item = player?.currentMediaItem
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    val choice = engine.takeIf { it != PlaybackEngine.AUTO }
                    Log.i(
                        ENGINE_LOG_TAG,
                        "user picked $engine",
                    )
                    applicationScope.launch {
                        mediaRepository.updateEngine(
                            uri = item.mediaId,
                            engine = choice,
                        )
                    }
                    // Only extras change, so the current engine keeps playing until the switch.
                    val pinned = item.withEngine(choice)
                    player.replaceMediaItem(
                        player.currentMediaItemIndex,
                        pinned,
                    )
                    engineSwitchedAutomatically = false
                    val switched = switchEngine(
                        engineFor(pinned),
                        transfer = true,
                    )
                    publishPlaybackState()
                    return@future SessionResult(
                        if (switched) {
                            SessionResult.RESULT_SUCCESS
                        } else {
                            SessionResult.RESULT_ERROR_INVALID_STATE
                        },
                    )
                }

                CustomCommands.SET_SURFACE_SIZE -> {
                    mpvPlayer?.setSurfaceSize(
                        width = args.getInt(CustomCommands.SURFACE_WIDTH_KEY),
                        height = args.getInt(CustomCommands.SURFACE_HEIGHT_KEY),
                    )
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.GET_SECONDARY_SUBTITLE -> {
                    return@future SessionResult(
                        SessionResult.RESULT_SUCCESS,
                        Bundle().apply {
                            putString(
                                CustomCommands.SECONDARY_SUBTITLE_KEY,
                                mpvPlayer?.secondarySubtitleGroupId,
                            )
                        },
                    )
                }

                CustomCommands.SET_SECONDARY_SUBTITLE -> {
                    val mpv = mpvPlayer
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_INVALID_STATE)
                    mpv.setSecondarySubtitle(args.getString(CustomCommands.SECONDARY_SUBTITLE_KEY))
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_VIDEO_ADJUSTMENTS -> {
                    val adjustments = args.getIntArray(CustomCommands.VIDEO_ADJUSTMENTS_KEY)
                        ?.toVideoAdjustments()
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE)
                    engineExtensions?.setVideoAdjustments(adjustments)
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_AUDIO_EFFECTS -> {
                    engineExtensions?.setAudioEffects(args.audioEffects())
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SHOW_POPUP -> {
                    return@future SessionResult(
                        if (showPopup()) {
                            SessionResult.RESULT_SUCCESS
                        } else {
                            SessionResult.RESULT_ERROR_PERMISSION_DENIED
                        },
                    )
                }

                CustomCommands.FRAME_STEP -> {
                    engineExtensions?.frameStep(
                        forward = args.getBoolean(
                            CustomCommands.FRAME_STEP_FORWARD_KEY,
                            true,
                        ),
                    )
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SEEK_SUBTITLE_LINE -> {
                    engineExtensions?.seekSubtitleLine(
                        forward = args.getBoolean(
                            CustomCommands.SUBTITLE_LINE_FORWARD_KEY,
                            true,
                        ),
                    )
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_SUBTITLE_LAYOUT -> {
                    engineExtensions?.setSubtitleLayout(
                        offsetY = args.getFloat(CustomCommands.SUBTITLE_OFFSET_Y_KEY),
                        textSize = args.getInt(
                            CustomCommands.SUBTITLE_TEXT_SIZE_KEY,
                            PlayerPreferences.DEFAULT_SUBTITLE_TEXT_SIZE,
                        ),
                    )
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_UPSCALER -> {
                    val upscaler = args.getString(CustomCommands.UPSCALER_KEY)
                        ?.let { value -> Upscaler.entries.find { it.name == value } }
                        ?: return@future SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE)
                    mpvPlayer?.let {
                        applyUpscaler(
                            it,
                            upscaler,
                        )
                    }
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.START_BACKGROUND_PLAYBACK -> {
                    return@future startBackgroundPlayback(
                        session,
                        args,
                    )
                }

                CustomCommands.STOP_PLAYER_SESSION -> {
                    savePositionAndStopSession()
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_SLEEP_TIMER -> {
                    setSleepTimer(minutes = args.getInt(CustomCommands.SLEEP_TIMER_MINUTES_KEY))
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }

                CustomCommands.SET_AB_LOOP -> {
                    setAbLoop(
                        startMs = args.getLong(
                            CustomCommands.AB_LOOP_START_KEY,
                            C.TIME_UNSET,
                        ),
                        endMs = args.getLong(
                            CustomCommands.AB_LOOP_END_KEY,
                            C.TIME_UNSET,
                        ),
                    )
                    saveAbLoop()
                    return@future SessionResult(SessionResult.RESULT_SUCCESS)
                }
            }
        }
    }

    private suspend fun startBackgroundPlayback(
        session: MediaSession,
        args: Bundle,
    ): SessionResult {
        val requestGeneration = ++playbackRequestGeneration
        val items = try {
            val binder = args.getBinder(CustomCommands.BACKGROUND_MEDIA_ITEMS_KEY)
                ?: return SessionResult(SessionError.ERROR_BAD_VALUE)
            withContext(Dispatchers.Default) {
                BundleListRetriever.getList(binder).map { MediaItem.fromBundle(it) }
            }
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            return SessionResult(SessionError.ERROR_BAD_VALUE)
        }
        val index = args.getInt(
            CustomCommands.BACKGROUND_START_INDEX_KEY,
            0,
        )
        val position = args.getLong(
            CustomCommands.BACKGROUND_START_POSITION_KEY,
            C.TIME_UNSET,
        )

        @Suppress("DEPRECATION")
        val speed = (args.get(CustomCommands.PLAYBACK_SPEED_KEY) as? Number)?.toFloat()
        if (items.isEmpty() || index !in items.indices ||
            items.any { it.localConfiguration?.uri == null } ||
            (position < 0 && position != C.TIME_UNSET) ||
            (
                args.containsKey(CustomCommands.PLAYBACK_SPEED_KEY) &&
                    (speed == null || !speed.isFinite() || speed <= 0)
                )
        ) {
            return SessionResult(SessionError.ERROR_BAD_VALUE)
        }
        if (requestGeneration != playbackRequestGeneration || mediaSession !== session) {
            return SessionResult(SessionError.ERROR_INVALID_STATE)
        }
        cancelPendingMediaItems()
        val generation = ++playbackRequestGeneration
        val updatedItems = withContext(Dispatchers.Default) {
            updatedMediaItemsWithMetadata(items)
        }
        if (generation != playbackRequestGeneration || mediaSession !== session) {
            return SessionResult(SessionError.ERROR_INVALID_STATE)
        }
        engineSwitchedAutomatically = false
        switchEngine(
            engineFor(updatedItems[index]),
            transfer = false,
        )
        return session.player.run {
            setMediaItems(
                updatedItems,
                index,
                position,
            )
            speed?.let(::setPlaybackSpeed)
            prepare()
            play()
            SessionResult(
                SessionResult.RESULT_SUCCESS,
                Bundle().apply {
                    putString(
                        CustomCommands.BACKGROUND_MEDIA_URI_KEY,
                        currentMediaItem?.localConfiguration?.uri?.toString(),
                    )
                    putLong(
                        CustomCommands.BACKGROUND_POSITION_KEY,
                        currentPosition,
                    )
                    putLong(
                        CustomCommands.BACKGROUND_DURATION_KEY,
                        duration,
                    )
                },
            )
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_RETAIN_PLAYBACK_GRANTS) {
            // A stop may arrive between the handoff acknowledgement and grant delivery.
            if (mediaSession?.player?.currentMediaItem == null) stopSelf(startId)
            // Keep the grant-bearing start record until stop so Android can revoke its grants.
            return START_REDELIVER_INTENT
        }
        return super.onStartCommand(
            intent,
            flags,
            startId,
        )
    }

    override fun onCreate() {
        super.onCreate()
        decoderManager = DecoderManager()
        val renderersFactory = DelayedAudioRenderersFactory(
            context = applicationContext,
            audioDelay = audioDelay,
            allowPassthrough = { playerPreferences.audioPassthrough },
        ).setDecoderManager(decoderManager = decoderManager)

        trackSelector = DefaultTrackSelector(applicationContext).apply {
            setParameters(
                buildUponParameters()
                    .setTunnelingEnabled(playerPreferences.enableTunneledPlayback)
                    .setPreferredAudioLanguage(playerPreferences.preferredAudioLanguage)
                    .setPreferredTextLanguage(playerPreferences.preferredSubtitleLanguage),
            )
        }

        val player = ExoPlayer.Builder(applicationContext)
            .setRenderersFactory(renderersFactory)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(
                ExternalAudioMediaSourceFactory(
                    ApiMediaSourceFactory(
                        applicationContext,
                        dataSourceFactory,
                        useNativeAssSubtitles = { playerPreferences.useNativeAssSubtitles },
                    ),
                ),
            )
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                playerPreferences.requireAudioFocus,
            )
            .setHandleAudioBecomingNoisy(playerPreferences.pauseOnHeadsetDisconnect)
            .build()
            .also {
                it.setPlaybackSpeed(playerPreferences.defaultPlaybackSpeed)
                it.addListener(playbackStateListener)
                it.pauseAtEndOfMediaItems = !playerPreferences.autoplay
                it.repeatMode = when (playerPreferences.loopMode) {
                    LoopMode.OFF -> Player.REPEAT_MODE_OFF
                    LoopMode.ONE -> Player.REPEAT_MODE_ONE
                    LoopMode.ALL -> Player.REPEAT_MODE_ALL
                }
            }

        decoderManager.attach(player = player)
        player.addAnalyticsListener(decoderAnalyticsListener)
        exoPlayer = player
        bluetoothOutput =
            BluetoothOutputTracker(this) { refreshDeviceAudioDelay() }.also { it.start() }
        media3Extensions = Media3EngineExtensions(
            player = player,
            audioDelay = audioDelay,
            isVolumeBoostEnabled = { playerPreferences.enableVolumeBoost },
            subtitleLines = SubtitleLines(
                player = player,
                context = applicationContext,
                scope = serviceScope,
            ),
        ).also {
            engineExtensions = it
            it.setVideoAdjustments(playerPreferences.videoAdjustments)
            it.setAudioEffects(playerPreferences.audioEffects)
        }

        try {
            mediaSession = MediaSession.Builder(
                this,
                player,
            ).apply {
                // Some Android 15 ROMs recycle shared artwork when resizing it above 500px.
                setBitmapLoader(
                    SizeLimitedBitmapLoader(
                        DataSourceBitmapLoader.Builder(this@PlayerService)
                            .setMaximumOutputDimension(MAX_SESSION_ARTWORK_SIZE * 2 - 1)
                            .build(),
                        MAX_SESSION_ARTWORK_SIZE,
                        false,
                    ),
                )
                setSessionActivity(
                    PendingIntent.getActivity(
                        this@PlayerService,
                        0,
                        Intent(
                            this@PlayerService,
                            PlayerActivity::class.java,
                        ),
                        PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
                setCallback(mediaSessionCallback)
                setSessionExtras(
                    Bundle().apply {
                        putString(
                            CustomCommands.ENGINE_KEY,
                            PlaybackEngine.MEDIA3.name,
                        )
                    },
                )
                setCustomLayout(
                    listOf(
                        CommandButton.Builder(ICON_UNDEFINED)
                            .setCustomIconResId(coreUiR.drawable.ic_close)
                            .setDisplayName(getString(coreUiR.string.stop_player_session))
                            .setSessionCommand(CustomCommands.STOP_PLAYER_SESSION.sessionCommand)
                            .setEnabled(true)
                            .build(),
                    ),
                )
            }.build()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player ?: return
        if (!player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            serviceScope.launch { savePositionAndStopSession() }
        }
    }

    private suspend fun savePositionAndStopSession() {
        hidePopup()
        cancelPendingMediaItems()
        val generation = ++playbackRequestGeneration
        mediaSession?.run {
            val mediaItem = player.currentMediaItem
            val position = player.currentPosition
            player.clearMediaItems()
            player.stop()
            mediaItem?.let {
                mediaRepository.updateMediumPosition(
                    uri = mediaItem.mediaId,
                    position = position,
                )
            }
        }
        if (generation == playbackRequestGeneration) stopSelf()
    }

    private fun cancelPendingMediaItems() {
        // Cancelling drains Media3's queued commands, which may submit another queue.
        while (true) {
            val request = pendingMediaItemsRequest ?: return
            pendingMediaItemsRequest = null
            request.cancel(false)
        }
    }

    override fun onDestroy() {
        cancelPendingMediaItems()
        super.onDestroy()
        val sessionPlayer = mediaSession?.player
        artworkLoadJob?.cancel()
        bluetoothOutput?.stop()
        bluetoothOutput = null
        hidePopup()
        media3Extensions?.release()
        media3Extensions = null
        engineExtensions = null
        mediaSession?.run {
            player.clearMediaItems()
            player.stop()
            player.removeListener(playbackStateListener)
            decoderManager.detach()
            player.release()
            release()
            mediaSession = null
        }
        httpBridge?.close()
        httpBridge = null
        // The session released its own player; release the engine that sat idle.
        mpvPlayer?.takeIf { it !== sessionPlayer }?.release()
        mpvPlayer = null
        exoPlayer?.takeIf { it !== sessionPlayer }?.release()
        exoPlayer = null
        // Queue release before a new service can open another connection.
        applicationScope.launch(start = CoroutineStart.UNDISPATCHED) { dataSourceFactory.release() }
        serviceScope.cancel()
    }

    private fun Long.validDurationOrNull(): Long? = takeIf { it != C.TIME_UNSET && it >= 0 }

    private suspend fun updatedMediaItemsWithMetadata(
        mediaItems: List<MediaItem>,
    ): List<MediaItem> = supervisorScope {
        mediaItems.map { mediaItem ->
            async {
                val uri = mediaItem.mediaId.toUri()
                val isNetwork = mediaItem.isNetworkMediaItem()

                val video = if (isNetwork) {
                    null
                } else {
                    mediaRepository.getVideoByUri(
                        uri = mediaItem.mediaId,
                    )
                }
                val videoState = mediaRepository.getVideoState(uri = mediaItem.mediaId)

                val externalSubs = videoState?.externalSubs ?: emptyList()
                val savedAudio = videoState?.externalAudio.orEmpty()
                val externalAudio = withContext(Dispatchers.IO) {
                    savedAudio.filter { uri ->
                        runCatching {
                            contentResolver.openAssetFileDescriptor(
                                uri,
                                "r",
                            )?.use { true } == true
                        }
                            .getOrDefault(defaultValue = false)
                    }
                }
                val localSubs = if (!isNetwork) {
                    (videoState?.path ?: getPath(uri = uri))?.let {
                        File(it).getLocalSubtitles(
                            context = this@PlayerService,
                            excludeSubsList = externalSubs,
                        )
                    } ?: emptyList()
                } else {
                    emptyList()
                }

                val existingSubConfigurations =
                    mediaItem.localConfiguration?.subtitleConfigurations ?: emptyList()
                val subConfigurations = (localSubs + externalSubs).map { subtitleUri ->
                    uriToSubtitleConfiguration(
                        uri = subtitleUri,
                        subtitleEncoding = playerPreferences.subtitleTextEncoding,
                    )
                }

                // Local items get a placeholder now and their real artwork in the background;
                // network items have no thumbnail to extract, so keep any supplied artwork.
                val artworkUri = if (isNetwork) {
                    mediaItem.mediaMetadata.artworkUri ?: getDefaultArtworkUri()
                } else {
                    getDefaultArtworkUri()
                }

                val title =
                    mediaItem.mediaMetadata.title ?: video?.nameWithExtension
                        ?: getFilenameFromUri(uri = uri)
                val positionMs = mediaItem.mediaMetadata.positionMs ?: videoState?.position
                val videoScale = mediaItem.mediaMetadata.videoZoom ?: videoState?.videoScale
                val audioTrackIndex =
                    mediaItem.mediaMetadata.audioTrackIndex ?: videoState?.audioTrackIndex
                val subtitleTrackIndex =
                    mediaItem.mediaMetadata.subtitleTrackIndex ?: videoState?.subtitleTrackIndex
                val subtitleDelay =
                    mediaItem.mediaMetadata.subtitleDelayMilliseconds
                        ?: videoState?.subtitleDelayMilliseconds
                val subtitleSpeed =
                    mediaItem.mediaMetadata.subtitleSpeed ?: videoState?.subtitleSpeed
                val audioDelay = mediaItem.mediaMetadata.audioDelayMilliseconds
                    ?: videoState?.audioDelayMilliseconds
                val videoDecoderMode = mediaItem.mediaMetadata.videoDecoderMode
                    ?: videoState?.videoDecoderMode?.toDecoderModeOrNull()
                val audioDecoderMode = mediaItem.mediaMetadata.audioDecoderMode
                    ?: videoState?.audioDecoderMode?.toDecoderModeOrNull()

                mediaItem.buildUpon().apply {
                    setSubtitleConfigurations(existingSubConfigurations + subConfigurations)
                    setMediaMetadata(
                        MediaMetadata.Builder().apply {
                            setTitle(title)
                            setArtworkUri(artworkUri)
                            setExtras(
                                positionMs = positionMs,
                                videoScale = videoScale,
                                audioTrackIndex = audioTrackIndex.takeIf {
                                    externalAudio == savedAudio
                                },
                                subtitleTrackIndex = subtitleTrackIndex,
                                subtitleDelayMilliseconds = subtitleDelay,
                                subtitleSpeed = subtitleSpeed,
                                videoDecoderMode = videoDecoderMode,
                                audioDecoderMode = audioDecoderMode,
                                ffmpegExtraction = mediaItem.mediaMetadata.ffmpegExtraction ||
                                    videoDecoderMode == DecoderMode.HW_PLUS,
                                audioDelayMilliseconds = audioDelay,
                                abLoopStartMs = mediaItem.mediaMetadata.abLoopStartMs
                                    ?: videoState?.abLoopStartMs,
                                abLoopEndMs = mediaItem.mediaMetadata.abLoopEndMs
                                    ?: videoState?.abLoopEndMs,
                            )
                        }.build(),
                    )
                }.build()
                    .withExternalAudio(uris = externalAudio)
                    .withEngine(mediaItem.mediaMetadata.engine ?: videoState?.engine)
            }
        }.awaitAll()
    }

    private fun publishDecoderState() {
        val session = mediaSession ?: return
        (session.player as? MpvPlayer)?.let { mpv ->
            val hardware = mpv.currentHwdec.let { !it.isNullOrEmpty() && it != "no" }
            session.sessionExtras = Bundle(session.sessionExtras).apply {
                putString(
                    CustomCommands.VIDEO_DECODER_MODE_KEY,
                    (if (hardware) DecoderMode.HARDWARE else DecoderMode.FFMPEG).name,
                )
                putString(
                    CustomCommands.AUDIO_DECODER_MODE_KEY,
                    DecoderMode.FFMPEG.name,
                )
                putString(
                    CustomCommands.DECODER_RECOVERY_STATUS_KEY,
                    DecoderRecoveryStatus.NONE.name,
                )
                remove(CustomCommands.DECODER_RECOVERY_TRACK_TYPE_KEY)
                remove(CustomCommands.UNSUPPORTED_DECODER_MODE_KEY)
            }
            return
        }
        val recoveryState = decoderRecoveryManager.state
        session.sessionExtras = Bundle(session.sessionExtras).apply {
            putString(
                CustomCommands.VIDEO_DECODER_MODE_KEY,
                decoderManager.activeVideoMode?.playerMode()?.let {
                    if (it == DecoderMode.HARDWARE &&
                        session.player.currentMediaItem?.usesFfmpegExtractor == true
                    ) {
                        DecoderMode.HW_PLUS
                    } else {
                        it
                    }
                }?.name,
            )
            putString(
                CustomCommands.AUDIO_DECODER_MODE_KEY,
                activeAudioMode?.name,
            )
            putString(
                CustomCommands.DECODER_RECOVERY_STATUS_KEY,
                recoveryState.status.name,
            )
            putString(
                CustomCommands.DECODER_RECOVERY_TRACK_TYPE_KEY,
                recoveryState.trackType?.name,
            )
            putString(
                CustomCommands.UNSUPPORTED_DECODER_MODE_KEY,
                recoveryState.unsupportedMode?.name,
            )
        }
    }

    private fun retryDecoderWith(retry: DecoderRetry): Boolean {
        val player = mediaSession?.player as? ExoPlayer ?: return false
        if (player.currentMediaItem == null ||
            !decoderRecoveryManager.takeRetry(retry)
        ) {
            return false
        }
        val shouldPrepare = player.playerError != null
        if (retry.trackType == DecoderTrackType.VIDEO &&
            player.currentPosition in 1L until DECODER_RESTART_WINDOW_MS
        ) {
            player.seekTo(0)
        }
        selectDecoder(
            retry.trackType,
            retry.mode,
        )
        if (shouldPrepare && player.mediaItemCount > 0) {
            player.prepare()
        }
        return true
    }

    private fun handleUnsupportedTracks(tracks: Tracks) {
        handleUnsupportedTrack(
            tracks = tracks,
            DecoderTrackType.VIDEO,
        )
        handleUnsupportedTrack(
            tracks = tracks,
            DecoderTrackType.AUDIO,
        )
    }

    private fun handleUnsupportedTrack(tracks: Tracks, trackType: DecoderTrackType) {
        val mediaTrackType = trackType.mediaTrackType
        val groups = tracks.groups.filter { it.type == mediaTrackType }
        val hasTrack =
            groups.isNotEmpty() || trackSelector.unmappedTrackCount(trackType = mediaTrackType) > 0
        if (!hasTrack || groups.any { it.isSupported(true) }) return

        handleDecoderFailure(trackType = trackType)
    }

    private fun handleDecoderFailure(
        trackType: DecoderTrackType,
        initializing: Boolean = false,
        retrySoftwareReader: Boolean = false,
    ) {
        val item = mediaSession?.player?.currentMediaItem ?: return
        val mode = when (trackType) {
            DecoderTrackType.VIDEO -> item.videoDecoderBackend
            DecoderTrackType.AUDIO -> item.mediaMetadata.audioDecoderMode ?: DecoderMode.AUTO
        }
        val recentVideoSelection = videoDecoderSelectionTimeMs?.let {
            SystemClock.elapsedRealtime() - it < DECODER_RESTART_WINDOW_MS
        } == true
        val retry = decoderRecoveryManager.onDecoderFailure(
            trackType = trackType,
            mode = mode,
            requestedMode = if (trackType ==
                DecoderTrackType.VIDEO
            ) {
                item.mediaMetadata.videoDecoderMode ?: mode
            } else {
                mode
            },
            // shortcut: use source eligibility until NextLib exposes native codec compatibility.
            retrySoftwareReader = retrySoftwareReader,
            canTryHwPlus = trackType == DecoderTrackType.VIDEO && !ffmpegReaderFailed &&
                item.copy(videoDecoderMode = DecoderMode.HW_PLUS).usesFfmpegExtractor,
            showConfirmation =
                trackType == DecoderTrackType.AUDIO || initializing || recentVideoSelection,
        )
        publishDecoderState()
        if (retry != null) {
            serviceScope.launch { retryDecoderWith(retry) }
            return
        }
        // Media3 tried every reader and decoder it has; mpv's own FFmpeg build may still play it.
        if (decoderRecoveryManager.state.status == DecoderRecoveryStatus.FAILED &&
            activeEngine == PlaybackEngine.MEDIA3 && forcedEngine(item) == null
        ) {
            fallBackToMpv()
        }
    }

    private fun selectDecoder(trackType: DecoderTrackType, mode: DecoderMode) {
        when (trackType) {
            DecoderTrackType.VIDEO -> decoderManager.selectVideoDecoder(
                mode = (
                    if (mode ==
                        DecoderMode.AUTO
                    ) {
                        DecoderMode.HARDWARE
                    } else {
                        mode
                    }
                    ).systemDecoderMode,
            )

            DecoderTrackType.AUDIO -> decoderManager.selectAudioDecoder(
                mode = mode.systemDecoderMode,
            )
        }
        val player = mediaSession?.player
        val mediaItem = player?.currentMediaItem
        if (mediaItem != null) {
            val updatedItem = when (trackType) {
                DecoderTrackType.VIDEO -> mediaItem.withVideoDecoder(
                    mode,
                    useFfmpegForSoftware = !ffmpegReaderFailed,
                )

                DecoderTrackType.AUDIO -> mediaItem.copy(audioDecoderMode = mode)
            }
            if (trackType == DecoderTrackType.VIDEO &&
                mediaItem.usesFfmpegExtractor != updatedItem.usesFfmpegExtractor
            ) {
                reloadSource(updatedItem)
            } else {
                player.replaceMediaItem(
                    player.currentMediaItemIndex,
                    updatedItem,
                )
            }
        }
        publishDecoderState()
    }

    private fun reloadSource(item: MediaItem) {
        val player = mediaSession?.player ?: return
        pendingSourceReloadId = item.mediaId
        player.reloadCurrentMediaItem(item)
    }

    private fun restoreDecoderChoices(mediaItem: MediaItem?) {
        val videoMode = mediaItem?.mediaMetadata?.videoDecoderMode ?: DecoderMode.AUTO
        val audioMode = mediaItem?.mediaMetadata?.audioDecoderMode ?: DecoderMode.AUTO
        selectDecoder(
            DecoderTrackType.VIDEO,
            mode = videoMode,
        )
        selectDecoder(
            DecoderTrackType.AUDIO,
            mode = audioMode,
        )
    }

    private fun DefaultTrackSelector.unmappedTrackCount(trackType: Int): Int {
        val trackGroups = currentMappedTrackInfo?.unmappedTrackGroups ?: return 0
        return (0 until trackGroups.length).count { index -> trackGroups[index].type == trackType }
    }

    private fun PlaybackException.decoderTrackType(): DecoderTrackType? {
        val playbackError = this as? ExoPlaybackException ?: return null
        val formatTrackType = MimeTypes.getTrackType(playbackError.rendererFormat?.sampleMimeType)
        val mediaTrackType = formatTrackType.takeIf {
            it == C.TRACK_TYPE_VIDEO || it == C.TRACK_TYPE_AUDIO
        } ?: trackSelector.currentMappedTrackInfo
            ?.takeIf { playbackError.rendererIndex in 0 until it.rendererCount }
            ?.getRendererType(playbackError.rendererIndex)

        return when (mediaTrackType) {
            C.TRACK_TYPE_VIDEO -> DecoderTrackType.VIDEO
            C.TRACK_TYPE_AUDIO -> DecoderTrackType.AUDIO
            else -> null
        }
    }

    private fun getDefaultArtworkUri(): Uri = Uri.Builder().apply {
        val defaultArtwork = R.drawable.artwork_default
        scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
        authority(resources.getResourcePackageName(defaultArtwork))
        appendPath(resources.getResourceTypeName(defaultArtwork))
        appendPath(resources.getResourceEntryName(defaultArtwork))
    }.build()

    private fun loadArtworkForCurrentMediaItem() {
        artworkLoadJob?.cancel()
        artworkLoadJob = serviceScope.launch(Dispatchers.Main) {
            val player = mediaSession?.player ?: return@launch
            val currentMediaItem = player.currentMediaItem ?: return@launch
            if (currentMediaItem.mediaMetadata.artworkData != null) return@launch

            val artworkUri = loadArtworkForMediaItem(mediaItem = currentMediaItem)
                ?: getDefaultArtworkUri()

            val updatedPlayer = mediaSession?.player ?: return@launch
            val updatedMediaItem = updatedPlayer.currentMediaItem ?: return@launch
            if (updatedMediaItem.mediaId != currentMediaItem.mediaId) return@launch

            updatedPlayer.replaceMediaItem(
                updatedPlayer.currentMediaItemIndex,
                updatedMediaItem.withArtwork(uri = artworkUri),
            )
        }
    }
    private suspend fun loadArtworkForMediaItem(mediaItem: MediaItem): Uri? =
        withContext(Dispatchers.IO) {
            val defaultArtwork = getDefaultArtworkUri()
            val uri = mediaItem.mediaMetadata.artworkUri
                ?.takeUnless { it == defaultArtwork }
                ?: if (mediaItem.isNetworkMediaItem()) {
                    return@withContext null
                } else {
                    mediaItem.mediaId.toUri()
                }
            return@withContext try {
                val request = ImageRequest.Builder(context = this@PlayerService)
                    .data(data = uri)
                    .size(
                        width = 512,
                        height = 512,
                    )
                    .build()
                imageLoader.execute(request = request)
                val diskCache = imageLoader.diskCache ?: return@withContext null
                return@withContext diskCache.openSnapshot(uri.toString())?.use { snapshot ->
                    snapshot.data.toFile().toUri()
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                null
            }
        }

    private fun MediaItem.isNetworkMediaItem(): Boolean {
        val uri = localConfiguration?.uri ?: return false
        return uri.scheme?.lowercase() in REMOTE_SCHEMES || NetworkUri.isNetworkUri(uri = uri)
    }

    private fun MediaItem.withArtwork(uri: Uri): MediaItem = buildUpon()
        .setMediaMetadata(
            mediaMetadata.buildUpon()
                .setArtworkUri(uri)
                .build(),
        )
        .build()
}

internal val PlaybackException.isDecoderFailure: Boolean
    get() = when (errorCode) {
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED,
        -> true

        else -> false
    }

private val DecoderTrackType.mediaTrackType: Int
    get() = when (this) {
        DecoderTrackType.VIDEO -> C.TRACK_TYPE_VIDEO
        DecoderTrackType.AUDIO -> C.TRACK_TYPE_AUDIO
    }

private const val DECODER_RESTART_WINDOW_MS = 5_000L
private const val DECODER_LOG_TAG = "Decoder"
private const val MAX_SESSION_ARTWORK_SIZE = 500

/** Schemes Media3 streams over the network itself, as opposed to reading from local storage. */
private val REMOTE_SCHEMES = setOf(
    "http",
    "https",
    "rtsp",
)

// Vendor MediaCodec decoders can omit both acceleration flags.
private fun String.toDecoderModeOrNull(): DecoderMode? = DecoderMode.entries.find {
    it.name == this
}

/** SW means mpv's software decoders; every other mode uses MediaCodec with copy-back. */
private fun DecoderMode.mpvHwdec(): MpvHwdec =
    if (this == DecoderMode.FFMPEG) MpvHwdec.SOFTWARE else MpvHwdec.HARDWARE

/** Shader files in the APK's assets, in the order mpv applies them. */
private val Upscaler.shaderAssets: List<String>
    get() = when (this) {
        Upscaler.OFF -> emptyList()

        Upscaler.ANIME4K -> listOf(
            "shaders/Anime4K_Clamp_Highlights.glsl",
            "shaders/Anime4K_Restore_CNN_S.glsl",
            "shaders/Anime4K_Upscale_CNN_x2_S.glsl",
        )

        Upscaler.FSR -> listOf("shaders/FSR.glsl")
    }

private const val ENGINE_LOG_TAG = "Engine"

internal fun String.audioDecoderMode(): DecoderMode =
    if (startsWith("ffmpeg")) DecoderMode.FFMPEG else DecoderMode.HARDWARE
