package dev.anilbeesetti.nextplayer.engine.mpv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.system.Os
import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import `is`.xyz.mpv.MPVLib
import `is`.xyz.mpv.MPVNode
import `is`.xyz.mpv.Utils
import java.io.File
import kotlin.math.pow
import kotlin.random.Random

/**
 * libmpv as a Media3 [Player]. The media session, notification, picture-in-picture and the player
 * UI work with it as they do with ExoPlayer. mpv draws video and subtitles itself into the surface
 * the UI attaches.
 *
 * libmpv runs one instance per process, so release this player before creating another.
 */
@UnstableApi
class MpvPlayer(context: Context, private val config: MpvConfig = MpvConfig()) :
    SimpleBasePlayer(Looper.getMainLooper()) {

    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(AudioManager::class.java)

    private val playlist = mutableListOf<MediaItem>()
    private val uids = mutableListOf<Long>()
    private var nextUid = 0L
    private var currentIndex = 0

    private var prepared = false
    private var playWhenReady = false
    private var playWhenReadyReason = Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST
    private var suppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_NONE
    private var fileLoaded = false
    private var ended = false
    private var waitingAtEnd = false
    private var pausedForCache = false
    private var error: PlaybackException? = null
    private var pendingDiscontinuityReason: Int? = null
    private var pendingSeekMs: Long? = null

    private var repeatMode = Player.REPEAT_MODE_OFF
    private var shuffleModeEnabled = false
    private var speed = 1f
    private var volume = 1f
    private var boostFactor = 1.0
    private var duckFactor = 1.0
    private var trackSelectionParameters = TrackSelectionParameters.DEFAULT
    private var mpvTracks = emptyList<MpvTrack>()
    private var tracks = Tracks.EMPTY
    private var videoWidth = 0
    private var videoHeight = 0
    private var videoRotation = 0
    private var durationUs = C.TIME_UNSET
    private var seekable = false
    private var surface: Surface? = null
    private var released = false

    @Volatile private var positionMs = 0L

    @Volatile private var positionUpdatedAtMs = 0L

    @Volatile private var playing = false

    @Volatile private var cachedUntilMs = 0L

    /** Pauses at the end of each item instead of moving on, like ExoPlayer's option. */
    var pauseAtEndOfMediaItems = false

    /** Seeks go to the nearest keyframe while the user drags the seek bar. */
    var scrubbing = false

    /** The hardware decoder mpv uses now (`mediacodec-copy`), or `no` for software. */
    var currentHwdec: String? = null
        private set

    /** Called on the main thread when [currentHwdec] changes. */
    var onHwdecChanged: ((String) -> Unit)? = null

    private fun setOptions() {
        val cacheDir = appContext.cacheDir.path
        listOf(
            "config" to "yes",
            "config-dir" to appContext.filesDir.path,
            "gpu-shader-cache-dir" to cacheDir,
            "icc-cache-dir" to cacheDir,
            // Video output starts once the UI attaches a surface.
            "vo" to "null",
            "gpu-context" to "android",
            "opengl-es" to "yes",
            "hwdec" to config.hwdec.value,
            "hwdec-codecs" to "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1",
            "ao" to "audiotrack,opensles",
            "tls-verify" to "yes",
            "tls-ca-file" to File(
                appContext.filesDir,
                "cacert.pem",
            ).path,
            "input-default-bindings" to "no",
            "keep-open" to "yes",
            "idle" to "yes",
            "force-window" to "no",
            "pause" to "yes",
            "ytdl" to "no",
            // The app finds sidecar subtitles and audio itself and passes them in.
            "sub-auto" to "no",
            "audio-file-auto" to "no",
            "volume-max" to "200",
            "demuxer-max-bytes" to "${64 * 1024 * 1024}",
            "demuxer-max-back-bytes" to "${32 * 1024 * 1024}",
            "alang" to config.preferredAudioLanguage,
            "slang" to config.preferredSubtitleLanguage,
        ).forEach { (name, value) ->
            if (value.isNotEmpty()) {
                MPVLib.setOptionString(
                    name,
                    value,
                )
            }
        }
    }

    private fun observeProperties() {
        listOf(
            "time-pos/full" to MPV_FORMAT_DOUBLE,
            "duration/full" to MPV_FORMAT_DOUBLE,
            "demuxer-cache-time" to MPV_FORMAT_DOUBLE,
            "paused-for-cache" to MPV_FORMAT_FLAG,
            "eof-reached" to MPV_FORMAT_FLAG,
            "seekable" to MPV_FORMAT_FLAG,
            "track-list" to MPV_FORMAT_NONE,
            "video-params/dw" to MPV_FORMAT_INT64,
            "video-params/dh" to MPV_FORMAT_INT64,
            "video-params/rotate" to MPV_FORMAT_INT64,
            "hwdec-current" to MPV_FORMAT_STRING,
        ).forEach { (name, format) ->
            MPVLib.observeProperty(
                name,
                format,
            )
        }
    }

    private val observer = object : MPVLib.EventObserver {
        override fun eventProperty(property: String) {
            if (property == "track-list") post { readTracks() }
        }

        override fun eventProperty(property: String, value: Long) {
            post {
                onLongProperty(
                    property,
                    value,
                )
            }
        }

        override fun eventProperty(property: String, value: Boolean) {
            post {
                onFlagProperty(
                    property,
                    value,
                )
            }
        }

        override fun eventProperty(property: String, value: String) {
            post {
                onStringProperty(
                    property,
                    value,
                )
            }
        }

        override fun eventProperty(property: String, value: Double) {
            when (property) {
                // Position updates come every frame; keep them off the main thread queue.
                "time-pos/full" -> {
                    positionMs = (value * 1000).toLong()
                    positionUpdatedAtMs = SystemClock.elapsedRealtime()
                }

                "demuxer-cache-time" -> cachedUntilMs = (value * 1000).toLong()

                else -> post {
                    onDoubleProperty(
                        property,
                        value,
                    )
                }
            }
        }

        override fun eventProperty(property: String, value: MPVNode) = Unit

        override fun event(eventId: Int, data: MPVNode) {
            post {
                onEvent(
                    eventId,
                    data,
                )
            }
        }
    }

    init {
        check(!instanceAlive) { "Only one MpvPlayer can exist at a time" }
        instanceAlive = true
        Utils.copyAssets(appContext)
        MPVLib.create(appContext)
        setOptions()
        MPVLib.init()
        observeProperties()
        MPVLib.addObserver(observer)
    }

    private fun post(block: () -> Unit) {
        handler.post { if (!released) block() }
    }

    private fun onEvent(eventId: Int, data: MPVNode) {
        when (eventId) {
            MPV_EVENT_FILE_LOADED -> {
                fileLoaded = true
                // A start position applies to one file; loops and reloads start from zero.
                MPVLib.setPropertyString(
                    "start",
                    "none",
                )
                playlist.getOrNull(currentIndex)?.let(::addSidecarFiles)
                applyDisabledTrackTypes()
                pendingSeekMs?.let { seekInFile(it) }
                pendingSeekMs = null
                readTracks()
                invalidateState()
            }

            MPV_EVENT_END_FILE -> {
                val reason = data.get("reason")?.asString()
                if (reason == "error") {
                    val message =
                        data.get("file_error")?.asString() ?: "mpv could not open the file"
                    Log.w(
                        TAG,
                        "playback error: $message",
                    )
                    error = PlaybackException(
                        message,
                        null,
                        if (message.contains("format")) {
                            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
                        } else {
                            PlaybackException.ERROR_CODE_IO_UNSPECIFIED
                        },
                    )
                    fileLoaded = false
                    invalidateState()
                }
            }

            MPV_EVENT_PLAYBACK_RESTART -> invalidateState()
        }
    }

    private fun onLongProperty(property: String, value: Long) {
        when (property) {
            "video-params/dw" -> videoWidth = value.toInt()
            "video-params/dh" -> videoHeight = value.toInt()
            "video-params/rotate" -> videoRotation = value.toInt()
            else -> return
        }
        invalidateState()
    }

    private fun onFlagProperty(property: String, value: Boolean) {
        when (property) {
            "paused-for-cache" -> pausedForCache = value
            "seekable" -> seekable = value
            "eof-reached" -> if (value && fileLoaded) onEndOfItem() else return
            else -> return
        }
        invalidateState()
    }

    private fun onStringProperty(property: String, value: String) {
        if (property != "hwdec-current" || value == currentHwdec) return
        currentHwdec = value
        onHwdecChanged?.invoke(value)
    }

    private fun onDoubleProperty(property: String, value: Double) {
        if (property != "duration/full") return
        durationUs = (value * 1_000_000).toLong()
        invalidateState()
    }

    private fun readTracks() {
        val node = runCatching { MPVLib.getPropertyNode("track-list") }.getOrNull() ?: return
        mpvTracks = parseTrackList(node)
        tracks = mpvTracks.toMedia3Tracks()
        invalidateState()
    }

    private fun onEndOfItem() {
        if (repeatMode == Player.REPEAT_MODE_ONE) return
        val next = nextIndex()
        when {
            next == null -> ended = true

            pauseAtEndOfMediaItems -> {
                playWhenReady = false
                playWhenReadyReason = Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM
                waitingAtEnd = true
            }

            else -> moveTo(next)
        }
    }

    private fun nextIndex(): Int? {
        if (playlist.isEmpty()) return null
        if (shuffleModeEnabled && playlist.size > 1) {
            return (playlist.indices - currentIndex).random(Random.Default)
        }
        return when {
            currentIndex + 1 < playlist.size -> currentIndex + 1
            repeatMode == Player.REPEAT_MODE_ALL -> 0
            else -> null
        }
    }

    private fun moveTo(index: Int) {
        currentIndex = index
        waitingAtEnd = false
        pendingDiscontinuityReason = Player.DISCONTINUITY_REASON_AUTO_TRANSITION
        loadCurrent(startPositionMs = 0)
    }

    private fun loadCurrent(startPositionMs: Long) {
        val item = playlist.getOrNull(currentIndex) ?: return
        val uri = item.localConfiguration?.uri ?: return
        fileLoaded = false
        ended = false
        waitingAtEnd = false
        error = null
        pendingSeekMs = null
        durationUs = C.TIME_UNSET
        seekable = false
        mpvTracks = emptyList()
        tracks = Tracks.EMPTY
        videoWidth = 0
        videoHeight = 0
        positionMs = startPositionMs.coerceAtLeast(0)
        positionUpdatedAtMs = SystemClock.elapsedRealtime()
        cachedUntilMs = 0
        MPVLib.setPropertyString(
            "start",
            if (startPositionMs > 0) "${startPositionMs / 1000.0}" else "none",
        )
        MPVLib.command(
            "loadfile",
            mpvUrl(uri),
            "replace",
        )
        applyPause()
    }

    private fun addSidecarFiles(item: MediaItem) {
        item.localConfiguration?.subtitleConfigurations?.forEach { subtitle ->
            MPVLib.command(
                "sub-add",
                mpvUrl(subtitle.uri),
                "auto",
                subtitle.label ?: subtitle.uri.lastPathSegment.orEmpty(),
                subtitle.language.orEmpty(),
            )
        }
    }

    /** mpv reads local files by path; other content URIs are handed over as file descriptors. */
    private fun mpvUrl(uri: Uri): String =
        config.resolveUrl(uri) ?: when (uri.scheme?.lowercase()) {
            "content" -> contentUrl(uri) ?: uri.toString()
            "file" -> uri.path ?: uri.toString()
            else -> uri.toString()
        }

    private fun contentUrl(uri: Uri): String? = runCatching {
        val descriptor = appContext.contentResolver.openFileDescriptor(
            uri,
            "r",
        ) ?: return null
        val path = runCatching { Os.readlink("/proc/self/fd/${descriptor.fd}") }.getOrNull()
        if (path != null && path.startsWith("/") && File(path).canRead()) {
            descriptor.close()
            path
        } else {
            "fdclose://${descriptor.detachFd()}"
        }
    }.getOrNull()

    private fun applyPause() {
        val pause = !playWhenReady || suppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE
        MPVLib.setPropertyBoolean(
            "pause",
            pause,
        )
    }

    private fun applyVolume() {
        MPVLib.setPropertyDouble(
            "volume",
            (volume * 100 * boostFactor * duckFactor).coerceIn(0.0..200.0),
        )
    }

    private fun applyDisabledTrackTypes() {
        TRACK_PROPERTIES.forEach { (trackType, _, property) ->
            if (trackType in trackSelectionParameters.disabledTrackTypes) {
                MPVLib.setPropertyString(
                    property,
                    "no",
                )
            }
        }
    }

    private fun applyTrackSelection(parameters: TrackSelectionParameters) {
        val previous = trackSelectionParameters
        TRACK_PROPERTIES.forEach { (trackType, mpvType, property) ->
            val id = parameters.overrides.values
                .firstOrNull { it.type == trackType }
                ?.let {
                    mpvTrackId(
                        it.mediaTrackGroup.id,
                        mpvType,
                    )
                }
            val value = when {
                trackType in parameters.disabledTrackTypes -> "no"
                id != null -> id.toString()
                trackType in previous.disabledTrackTypes -> "auto"
                else -> return@forEach
            }
            MPVLib.setPropertyString(
                property,
                value,
            )
        }
    }

    // Media3 allows an error only in STATE_IDLE and an empty playlist only in IDLE or ENDED.
    private fun playbackState(): Int = when {
        error != null -> Player.STATE_IDLE
        playlist.isEmpty() -> if (prepared) Player.STATE_ENDED else Player.STATE_IDLE
        !prepared -> Player.STATE_IDLE
        ended -> Player.STATE_ENDED
        !fileLoaded || pausedForCache -> Player.STATE_BUFFERING
        else -> Player.STATE_READY
    }

    private fun currentPositionMs(): Long {
        val base = positionMs
        if (!playing) return base
        val elapsed = (SystemClock.elapsedRealtime() - positionUpdatedAtMs).coerceIn(0L..1_000L)
        return base + (elapsed * speed).toLong()
    }

    override fun getState(): State {
        val playbackState = playbackState()
        playing = playWhenReady && playbackState == Player.STATE_READY &&
            suppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE
        val rotated = videoRotation % 180 != 0
        val builder = State.Builder()
            .setAvailableCommands(COMMANDS)
            .setPlayWhenReady(
                playWhenReady,
                playWhenReadyReason,
            )
            .setPlaybackState(playbackState)
            .setPlaybackSuppressionReason(suppressionReason)
            .setPlayerError(error)
            .setRepeatMode(repeatMode)
            .setShuffleModeEnabled(shuffleModeEnabled)
            // Loading is only allowed while buffering.
            .setIsLoading(playbackState == Player.STATE_BUFFERING && !fileLoaded)
            .setPlaybackParameters(PlaybackParameters(speed))
            .setTrackSelectionParameters(trackSelectionParameters)
            .setAudioAttributes(AUDIO_ATTRIBUTES)
            .setVolume(volume)
            .setVideoSize(
                if (videoWidth > 0 && videoHeight > 0) {
                    VideoSize(
                        if (rotated) videoHeight else videoWidth,
                        if (rotated) videoWidth else videoHeight,
                    )
                } else {
                    VideoSize.UNKNOWN
                },
            )
            .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
            .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
            .setPlaylist(playlist.indices.map(::mediaItemData))
            .setContentPositionMs(PositionSupplier { currentPositionMs() })
            .setContentBufferedPositionMs(
                PositionSupplier {
                    maxOf(
                        cachedUntilMs,
                        currentPositionMs(),
                    )
                },
            )
        if (playlist.isNotEmpty()) builder.setCurrentMediaItemIndex(currentIndex)
        pendingDiscontinuityReason?.let { reason ->
            builder.setPositionDiscontinuity(
                reason,
                positionMs,
            )
        }
        pendingDiscontinuityReason = null
        return builder.build()
    }

    private fun mediaItemData(index: Int): MediaItemData {
        val isCurrent = index == currentIndex
        return MediaItemData.Builder(uids[index])
            .setMediaItem(playlist[index])
            .setDurationUs(if (isCurrent) durationUs else C.TIME_UNSET)
            .setIsSeekable(isCurrent && seekable)
            .setTracks(if (isCurrent) tracks else Tracks.EMPTY)
            .build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        this.playWhenReady = playWhenReady
        playWhenReadyReason = Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST
        if (playWhenReady) {
            requestAudioFocus()
            registerNoisyReceiver()
            if (waitingAtEnd) nextIndex()?.let(::moveTo)
        } else {
            unregisterNoisyReceiver()
        }
        applyPause()
        return done()
    }

    override fun handlePrepare(): ListenableFuture<*> {
        prepared = true
        error = null
        if (playlist.isNotEmpty()) loadCurrent(startPositionMs = positionMs)
        return done()
    }

    override fun handleStop(): ListenableFuture<*> {
        prepared = false
        fileLoaded = false
        MPVLib.command("stop")
        abandonAudioFocus()
        unregisterNoisyReceiver()
        return done()
    }

    override fun handleRelease(): ListenableFuture<*> {
        if (released) return done()
        released = true
        handler.removeCallbacksAndMessages(null)
        abandonAudioFocus()
        unregisterNoisyReceiver()
        MPVLib.removeObserver(observer)
        detachSurface()
        MPVLib.destroy()
        instanceAlive = false
        return done()
    }

    override fun handleSetRepeatMode(repeatMode: Int): ListenableFuture<*> {
        this.repeatMode = repeatMode
        MPVLib.setPropertyString(
            "loop-file",
            if (repeatMode == Player.REPEAT_MODE_ONE) "inf" else "no",
        )
        return done()
    }

    override fun handleSetShuffleModeEnabled(shuffleModeEnabled: Boolean): ListenableFuture<*> {
        this.shuffleModeEnabled = shuffleModeEnabled
        return done()
    }

    override fun handleSetPlaybackParameters(
        playbackParameters: PlaybackParameters,
    ): ListenableFuture<*> {
        speed = playbackParameters.speed
        MPVLib.setPropertyDouble(
            "speed",
            speed.toDouble(),
        )
        return done()
    }

    override fun handleSetTrackSelectionParameters(
        trackSelectionParameters: TrackSelectionParameters,
    ): ListenableFuture<*> {
        applyTrackSelection(trackSelectionParameters)
        this.trackSelectionParameters = trackSelectionParameters
        return done()
    }

    override fun handleSetVolume(volume: Float): ListenableFuture<*> {
        this.volume = volume.coerceIn(0f..1f)
        applyVolume()
        return done()
    }

    override fun handleSetVolume(volume: Float, volumeOperationType: Int): ListenableFuture<*> =
        handleSetVolume(volume)

    override fun handleSetVideoOutput(videoOutput: Any): ListenableFuture<*> {
        val newSurface = when (videoOutput) {
            is Surface -> videoOutput
            is SurfaceHolder -> videoOutput.surface
            is SurfaceView -> videoOutput.holder.surface
            else -> null
        }
        if (newSurface != null && newSurface.isValid) attachSurface(newSurface)
        return done()
    }

    override fun handleClearVideoOutput(videoOutput: Any?): ListenableFuture<*> {
        val oldSurface = when (videoOutput) {
            is Surface -> videoOutput
            is SurfaceHolder -> videoOutput.surface
            is SurfaceView -> videoOutput.holder.surface
            else -> null
        }
        // A screen that is going away may clear its own surface after another one took over, such
        // as the popup window; only the surface mpv draws on now may be taken away.
        if (oldSurface == null || oldSurface === surface) detachSurface()
        return done()
    }

    override fun handleSetMediaItems(
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<*> {
        playlist.clear()
        uids.clear()
        mediaItems.forEach { item ->
            playlist.add(item)
            uids.add(nextUid++)
        }
        currentIndex = if (startIndex == C.INDEX_UNSET) 0 else startIndex
        currentIndex = currentIndex.coerceIn(
            0..maxOf(
                0,
                playlist.lastIndex,
            ),
        )
        val start = if (startPositionMs == C.TIME_UNSET) 0 else startPositionMs
        when {
            playlist.isEmpty() -> stopFile()
            prepared -> loadCurrent(startPositionMs = start)
            else -> positionMs = start
        }
        return done()
    }

    override fun handleAddMediaItems(index: Int, mediaItems: List<MediaItem>): ListenableFuture<*> {
        val wasEmpty = playlist.isEmpty()
        val at = index.coerceIn(0..playlist.size)
        mediaItems.forEachIndexed { offset, item ->
            playlist.add(
                at + offset,
                item,
            )
            uids.add(
                at + offset,
                nextUid++,
            )
        }
        if (wasEmpty) {
            currentIndex = 0
            if (prepared) loadCurrent(startPositionMs = 0)
        } else if (at <= currentIndex) {
            currentIndex += mediaItems.size
        }
        return done()
    }

    override fun handleRemoveMediaItems(fromIndex: Int, toIndex: Int): ListenableFuture<*> {
        val to = toIndex.coerceAtMost(playlist.size)
        if (fromIndex >= to) return done()
        val removedCurrent = currentIndex in fromIndex until to
        repeat(to - fromIndex) {
            playlist.removeAt(fromIndex)
            uids.removeAt(fromIndex)
        }
        when {
            playlist.isEmpty() -> {
                currentIndex = 0
                stopFile()
            }

            removedCurrent -> {
                currentIndex = fromIndex.coerceAtMost(playlist.lastIndex)
                if (prepared) loadCurrent(startPositionMs = 0)
            }

            currentIndex >= to -> currentIndex -= to - fromIndex
        }
        return done()
    }

    override fun handleMoveMediaItems(
        fromIndex: Int,
        toIndex: Int,
        newIndex: Int,
    ): ListenableFuture<*> {
        val currentUid = uids.getOrNull(currentIndex)
        val items = playlist.subList(
            fromIndex,
            toIndex,
        ).toList()
        val itemUids = uids.subList(
            fromIndex,
            toIndex,
        ).toList()
        repeat(toIndex - fromIndex) {
            playlist.removeAt(fromIndex)
            uids.removeAt(fromIndex)
        }
        val at = newIndex.coerceIn(0..playlist.size)
        playlist.addAll(
            at,
            items,
        )
        uids.addAll(
            at,
            itemUids,
        )
        currentIndex = uids.indexOf(currentUid).coerceAtLeast(0)
        return done()
    }

    override fun handleReplaceMediaItems(
        fromIndex: Int,
        toIndex: Int,
        mediaItems: List<MediaItem>,
    ): ListenableFuture<*> {
        val to = toIndex.coerceAtMost(playlist.size)
        if (to - fromIndex != mediaItems.size) {
            handleRemoveMediaItems(
                fromIndex,
                to,
            )
            return handleAddMediaItems(
                fromIndex,
                mediaItems,
            )
        }
        mediaItems.forEachIndexed { offset, item ->
            val index = fromIndex + offset
            val old = playlist[index]
            playlist[index] = item
            // Metadata-only updates of the playing item must not restart it.
            val sameSource = old.mediaId == item.mediaId &&
                old.localConfiguration?.uri == item.localConfiguration?.uri
            if (!sameSource) {
                uids[index] = nextUid++
                if (index == currentIndex && prepared) loadCurrent(startPositionMs = 0)
            }
        }
        return done()
    }

    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int,
    ): ListenableFuture<*> {
        if (mediaItemIndex !in playlist.indices) return done()
        val target = if (positionMs == C.TIME_UNSET) 0 else positionMs.coerceAtLeast(0)
        when {
            mediaItemIndex != currentIndex || error != null || !prepared -> {
                currentIndex = mediaItemIndex
                if (prepared) loadCurrent(startPositionMs = target) else this.positionMs = target
            }

            // The file is still opening; seek once it has loaded.
            !fileLoaded -> {
                pendingSeekMs = target
                this.positionMs = target
            }

            else -> seekInFile(target)
        }
        return done()
    }

    private fun seekInFile(targetMs: Long) {
        ended = false
        waitingAtEnd = false
        positionMs = targetMs
        positionUpdatedAtMs = SystemClock.elapsedRealtime()
        MPVLib.command(
            "seek",
            "${targetMs / 1000.0}",
            if (scrubbing) "absolute+keyframes" else "absolute",
        )
        applyPause()
    }

    private fun stopFile() {
        fileLoaded = false
        MPVLib.command("stop")
    }

    private fun attachSurface(newSurface: Surface) {
        if (surface === newSurface) return
        if (surface != null) detachSurface()
        surface = newSurface
        MPVLib.attachSurface(newSurface)
        MPVLib.setOptionString(
            "force-window",
            "yes",
        )
        MPVLib.setPropertyString(
            "vo",
            "gpu",
        )
    }

    private fun detachSurface() {
        if (surface == null) return
        MPVLib.setPropertyString(
            "vo",
            "null",
        )
        MPVLib.setPropertyString(
            "force-window",
            "no",
        )
        MPVLib.detachSurface()
        surface = null
    }

    /** mpv can't query a surface's size after it changes, so the UI reports it. */
    fun setSurfaceSize(width: Int, height: Int) {
        if (released || width <= 0 || height <= 0) return
        MPVLib.setPropertyString(
            "android-surface-size",
            "${width}x$height",
        )
    }

    /** Positive values show subtitles later. */
    var subtitleDelayMs: Long
        get() = secondsProperty("sub-delay")
        set(value) = setSecondsProperty(
            "sub-delay",
            value,
        )

    var subtitleSpeed: Float
        get() = MPVLib.getPropertyDouble("sub-speed")?.toFloat() ?: 1f
        set(value) {
            MPVLib.setPropertyDouble(
                "sub-speed",
                value.takeIf { it > 0f }?.toDouble() ?: 1.0,
            )
        }

    /** Positive values play the audio later than the picture. */
    var audioDelayMs: Long
        get() = secondsProperty("audio-delay")
        set(value) = setSecondsProperty(
            "audio-delay",
            value,
        )

    /** Loudness boost in millibels, like Android's LoudnessEnhancer; mpv allows up to 200%. */
    var volumeGainMb: Int = 0
        set(value) {
            field = value.coerceAtLeast(0)
            boostFactor = 10.0.pow(field / 2000.0)
            applyVolume()
        }

    /** Loops between the points; [C.TIME_UNSET] clears the loop. */
    fun setAbLoop(startMs: Long, endMs: Long) {
        val valid = startMs != C.TIME_UNSET && endMs != C.TIME_UNSET && endMs > startMs
        MPVLib.setPropertyString(
            "ab-loop-a",
            if (valid) "${startMs / 1000.0}" else "no",
        )
        MPVLib.setPropertyString(
            "ab-loop-b",
            if (valid) "${endMs / 1000.0}" else "no",
        )
    }

    /** Switches decoders without restarting the file. */
    fun setHwdec(hwdec: MpvHwdec) {
        MPVLib.setPropertyString(
            "hwdec",
            hwdec.value,
        )
    }

    /** Shows a second subtitle track at the top; null hides it. */
    fun setSecondarySubtitle(groupId: String?) {
        val id = groupId?.let {
            mpvTrackId(
                it,
                MPV_SUB,
            )
        }
        MPVLib.setPropertyString(
            "secondary-sid",
            id?.toString() ?: "no",
        )
    }

    /** Track group ID of the secondary subtitle, or null. */
    val secondarySubtitleGroupId: String?
        get() = MPVLib.getPropertyString("secondary-sid")?.toIntOrNull()?.let {
            groupId(
                MPV_SUB,
                it,
            )
        }

    /** Picture adjustments from -100 to 100; 0 leaves the picture as it is. */
    fun setVideoAdjustments(
        brightness: Int,
        contrast: Int,
        saturation: Int,
        gamma: Int,
        hue: Int,
    ) {
        listOf(
            "brightness" to brightness,
            "contrast" to contrast,
            "saturation" to saturation,
            "gamma" to gamma,
            "hue" to hue,
        ).forEach { (name, value) ->
            MPVLib.setPropertyInt(
                name,
                value.coerceIn(-100..100),
            )
        }
    }

    /** Pauses and shows the next or previous frame. */
    fun frameStep(forward: Boolean) {
        if (!fileLoaded) return
        playWhenReady = false
        playWhenReadyReason = Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST
        MPVLib.command(if (forward) "frame-step" else "frame-back-step")
        invalidateState()
        // A frame step isn't a seek, so tell controllers about the new position once it lands.
        handler.postDelayed(
            {
                if (!released) {
                    pendingDiscontinuityReason = Player.DISCONTINUITY_REASON_SEEK
                    invalidateState()
                }
            },
            FRAME_STEP_SETTLE_MS,
        )
    }

    /** An mpv `af` filter chain, such as `lavfi=[equalizer=...]`; empty removes all filters. */
    fun setAudioFilter(filter: String) {
        MPVLib.setPropertyString(
            "af",
            filter,
        )
    }

    /** Codecs sent undecoded to the audio output, such as `ac3` or `dts`; empty decodes all. */
    fun setAudioPassthrough(codecs: List<String>) {
        MPVLib.setPropertyString(
            "audio-spdif",
            codecs.joinToString(separator = ","),
        )
    }

    /** Jumps to the start of the subtitle line [lines] away, such as -1 for the previous one. */
    fun seekSubtitleLine(lines: Int) {
        MPVLib.command(
            "sub-seek",
            lines.toString(),
        )
    }

    /**
     * Puts the bottom of the subtitles [position] percent down the picture, where 100 is their
     * usual spot, and draws text subtitles at [scale] times their size.
     */
    fun setSubtitleLayout(position: Int, scale: Float) {
        MPVLib.setPropertyInt(
            "sub-pos",
            position.coerceIn(0..150),
        )
        MPVLib.setPropertyDouble(
            "sub-scale",
            scale.coerceIn(0.1f..5f).toDouble(),
        )
    }

    /** GLSL shader files applied to the video in order; empty turns shaders off. */
    fun setShaders(paths: List<String>) {
        MPVLib.command(
            "change-list",
            "glsl-shaders",
            "set",
            paths.joinToString(separator = ":"),
        )
    }

    private fun secondsProperty(name: String): Long =
        ((MPVLib.getPropertyDouble(name) ?: 0.0) * 1000).toLong()

    private fun setSecondsProperty(name: String, valueMs: Long) {
        MPVLib.setPropertyDouble(
            name,
            valueMs / 1000.0,
        )
    }

    private var focusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var resumeOnFocusGain = false

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        handler.post { if (!released) onAudioFocusChange(change) }
    }

    private fun requestAudioFocus() {
        if (!config.handleAudioFocus || hasAudioFocus) return
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(AUDIO_ATTRIBUTES.audioAttributesV21.audioAttributes)
                .setOnAudioFocusChangeListener(
                    focusListener,
                    handler,
                )
                .build()
            focusRequest = request
            audioManager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            )
        }
        hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        if (!hasAudioFocus) return
        hasAudioFocus = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(focusListener)
        }
    }

    private fun onAudioFocusChange(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                duckFactor = 1.0
                applyVolume()
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    suppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_NONE
                }
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                duckFactor = DUCK_VOLUME
                applyVolume()
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (playWhenReady) {
                    resumeOnFocusGain = true
                    suppressionReason =
                        Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS
                }
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                resumeOnFocusGain = false
                playWhenReady = false
                playWhenReadyReason = Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS
            }

            else -> return
        }
        applyPause()
        invalidateState()
    }

    private var noisyReceiverRegistered = false
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != AudioManager.ACTION_AUDIO_BECOMING_NOISY) return
            if (!playWhenReady || !config.pauseOnHeadsetDisconnect) return
            playWhenReady = false
            playWhenReadyReason = Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY
            applyPause()
            invalidateState()
        }
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        ContextCompat.registerReceiver(
            appContext,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        noisyReceiverRegistered = true
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        appContext.unregisterReceiver(noisyReceiver)
        noisyReceiverRegistered = false
    }

    private fun done(): ListenableFuture<*> = Futures.immediateVoidFuture()

    private companion object {
        const val TAG = "MpvPlayer"
        const val SEEK_INCREMENT_MS = 10_000L
        const val DUCK_VOLUME = 0.2
        const val FRAME_STEP_SETTLE_MS = 150L

        const val MPV_FORMAT_NONE = 0
        const val MPV_FORMAT_STRING = 1
        const val MPV_FORMAT_FLAG = 3
        const val MPV_FORMAT_INT64 = 4
        const val MPV_FORMAT_DOUBLE = 5

        const val MPV_EVENT_END_FILE = 7
        const val MPV_EVENT_FILE_LOADED = 8
        const val MPV_EVENT_PLAYBACK_RESTART = 21

        @Volatile var instanceAlive = false

        /** Media3 track type, mpv track type and the mpv property that selects it. */
        val TRACK_PROPERTIES = listOf(
            Triple(
                C.TRACK_TYPE_VIDEO,
                MPV_VIDEO,
                "vid",
            ),
            Triple(
                C.TRACK_TYPE_AUDIO,
                MPV_AUDIO,
                "aid",
            ),
            Triple(
                C.TRACK_TYPE_TEXT,
                MPV_SUB,
                "sid",
            ),
        )

        val AUDIO_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val COMMANDS: Player.Commands = Player.Commands.Builder()
            .addAll(
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_PREPARE,
                Player.COMMAND_STOP,
                Player.COMMAND_RELEASE,
                Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_MEDIA_ITEM,
                Player.COMMAND_SEEK_BACK,
                Player.COMMAND_SEEK_FORWARD,
                Player.COMMAND_SET_SPEED_AND_PITCH,
                Player.COMMAND_SET_SHUFFLE_MODE,
                Player.COMMAND_SET_REPEAT_MODE,
                Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                Player.COMMAND_GET_TIMELINE,
                Player.COMMAND_GET_METADATA,
                Player.COMMAND_SET_MEDIA_ITEM,
                Player.COMMAND_CHANGE_MEDIA_ITEMS,
                Player.COMMAND_GET_TRACKS,
                Player.COMMAND_GET_AUDIO_ATTRIBUTES,
                Player.COMMAND_GET_VOLUME,
                Player.COMMAND_SET_VOLUME,
                Player.COMMAND_SET_VIDEO_SURFACE,
                Player.COMMAND_SET_TRACK_SELECTION_PARAMETERS,
            )
            .build()
    }
}

/** Decoder choices on mpv. Zero-copy `mediacodec` is left out: it can't draw subtitles. */
enum class MpvHwdec(val value: String) {
    HARDWARE("mediacodec-copy"),
    SOFTWARE("no"),
}

/** Options fixed when the player starts. */
data class MpvConfig(
    val hwdec: MpvHwdec = MpvHwdec.HARDWARE,
    val preferredAudioLanguage: String = "",
    val preferredSubtitleLanguage: String = "",
    val handleAudioFocus: Boolean = true,
    val pauseOnHeadsetDisconnect: Boolean = true,
    /** Maps URIs mpv can't open itself, such as network shares, to URLs it can; null keeps them. */
    val resolveUrl: (Uri) -> String? = { null },
)

internal fun parseTrackList(node: MPVNode): List<MpvTrack> = node.asArray()?.mapNotNull { track ->
    val id = track.get("id")?.asInt()?.toInt() ?: return@mapNotNull null
    val type = track.get("type")?.asString() ?: return@mapNotNull null
    MpvTrack(
        id = id,
        type = type,
        title = track.get("title")?.asString(),
        language = track.get("lang")?.asString(),
        codec = track.get("codec")?.asString(),
        selected = track.get("selected")?.asBoolean() == true,
        isDefault = track.get("default")?.asBoolean() == true,
        forced = track.get("forced")?.asBoolean() == true,
        image = track.get("image")?.asBoolean() == true,
        externalFilename = track.get("external-filename")?.asString(),
        width = track.get("demux-w")?.asInt()?.toInt(),
        height = track.get("demux-h")?.asInt()?.toInt(),
        frameRate = track.get("demux-fps")?.asDouble(),
        channelCount = track.get("demux-channel-count")?.asInt()?.toInt(),
        sampleRate = track.get("demux-samplerate")?.asInt()?.toInt(),
    )
}.orEmpty()
