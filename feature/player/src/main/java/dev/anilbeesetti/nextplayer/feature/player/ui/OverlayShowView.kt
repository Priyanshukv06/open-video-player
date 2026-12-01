package dev.anilbeesetti.nextplayer.feature.player.ui

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.extractor.metadata.Chapter
import dev.anilbeesetti.nextplayer.core.model.AudioEffects
import dev.anilbeesetti.nextplayer.core.model.Bookmark
import dev.anilbeesetti.nextplayer.core.model.MediaInfo
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.Upscaler
import dev.anilbeesetti.nextplayer.core.model.VideoAdjustments
import dev.anilbeesetti.nextplayer.core.model.VideoContentScale
import dev.anilbeesetti.nextplayer.feature.player.AbLoop
import dev.anilbeesetti.nextplayer.feature.player.NightMode
import dev.anilbeesetti.nextplayer.feature.player.extensions.noRippleClickable
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.state.SubtitleOptionsEvent
import dev.anilbeesetti.nextplayer.feature.player.state.rememberCastState
import java.util.Locale

@Composable
fun BoxScope.OverlayShowView(
    player: Player,
    playerPreferences: PlayerPreferences,
    onPlayerPreferencesChange: ((PlayerPreferences) -> PlayerPreferences) -> Unit,
    overlayView: OverlayView?,
    videoDecoderMode: DecoderMode?,
    audioDecoderMode: DecoderMode?,
    videoContentScale: VideoContentScale,
    chapters: List<Chapter>,
    currentChapterIndex: Int,
    renamedVideoTitles: Map<Uri, String>,
    inlineActionCount: Int,
    mediaInfo: MediaInfo?,
    onChapterSelected: (Chapter) -> Unit,
    onDismiss: () -> Unit,
    onShowOverlay: (OverlayView) -> Unit,
    onShare: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onInfo: (() -> Unit)?,
    onDismissInfo: () -> Unit,
    onVideoDecoderModeSelected: (DecoderMode) -> Unit,
    onAudioDecoderModeSelected: (DecoderMode) -> Unit,
    onSelectSubtitleClick: () -> Unit,
    onSelectAudioClick: () -> Unit,
    onSubtitleOptionEvent: (SubtitleOptionsEvent) -> Unit,
    onVideoContentScaleChanged: (VideoContentScale) -> Unit,
    sleepTimerMinutes: Int = 0,
    sleepTimerEndsAt: Long? = null,
    abLoop: AbLoop = AbLoop(),
    onSleepTimerSelected: (minutes: Int) -> Unit = {},
    onAbRepeatClick: () -> Unit = {},
    nightMode: NightMode = NightMode(),
    onNightModeChange: (NightMode) -> Unit = {},
    onSaveNightMode: () -> Unit = {},
    isMuted: Boolean = false,
    onMuteClick: () -> Unit = {},
    onKidsLock: (pinScreen: Boolean) -> Unit = {},
    onAudioDelayChanged: (mediaItem: MediaItem, delayMs: Long) -> Unit = { _, _ -> },
    engine: PlaybackEngine = PlaybackEngine.MEDIA3,
    engineChoice: PlaybackEngine = PlaybackEngine.AUTO,
    onEngineSelected: (PlaybackEngine) -> Unit = {},
    onUpscalerSelected: (Upscaler) -> Unit = {},
    videoAdjustments: VideoAdjustments = VideoAdjustments(),
    onVideoAdjustmentsChange: (VideoAdjustments) -> Unit = {},
    onSaveVideoAdjustments: () -> Unit = {},
    onFrameStep: (forward: Boolean) -> Unit = {},
    onScreenshot: () -> Unit = {},
    onPopup: () -> Unit = {},
    bookmarks: List<Bookmark> = emptyList(),
    onAddBookmark: (positionMs: Long) -> Unit = {},
    onDeleteBookmark: (Bookmark) -> Unit = {},
    audioEffects: AudioEffects = AudioEffects(),
    onAudioEffectsChange: (AudioEffects) -> Unit = {},
    onSaveAudioEffects: () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .then(
                other = if (overlayView != null) {
                    Modifier.noRippleClickable(onClick = onDismiss)
                } else {
                    Modifier
                },
            ),
    )

    AudioTrackSelectorView(
        show = overlayView == OverlayView.AUDIO_SELECTOR,
        player = player,
        onSelectAudioClick = onSelectAudioClick,
        onDismiss = onDismiss,
        onAudioDelayChanged = onAudioDelayChanged,
        onAudioEffectsClick = { onShowOverlay(OverlayView.AUDIO_EFFECTS) },
    )
    AudioEffectsView(
        show = overlayView == OverlayView.AUDIO_EFFECTS,
        effects = audioEffects,
        onChange = onAudioEffectsChange,
        onSave = onSaveAudioEffects,
    )

    DecoderSelectorView(
        show = overlayView == OverlayView.DECODER_SELECTOR,
        videoMode = videoDecoderMode,
        audioMode = audioDecoderMode,
        onVideoModeSelected = onVideoDecoderModeSelected,
        onAudioModeSelected = onAudioDecoderModeSelected,
        engine = engine,
        engineChoice = engineChoice,
        onEngineSelected = onEngineSelected,
        upscaler = playerPreferences.upscaler,
        onUpscalerSelected = onUpscalerSelected,
    )

    SubtitleSelectorView(
        show = overlayView == OverlayView.SUBTITLE_SELECTOR,
        player = player,
        preferences = playerPreferences,
        onPreferencesChange = onPlayerPreferencesChange,
        onSelectSubtitleClick = onSelectSubtitleClick,
        onEvent = onSubtitleOptionEvent,
        onDismiss = onDismiss,
        showSecondarySubtitle = engine == PlaybackEngine.MPV,
        onSearchOnlineClick = { onShowOverlay(OverlayView.ONLINE_SUBTITLES) },
    )
    OnlineSubtitlesView(
        show = overlayView == OverlayView.ONLINE_SUBTITLES,
        player = player,
        defaultLanguages = playerPreferences.preferredSubtitleLanguage.ifBlank {
            Locale.getDefault().language
        },
        onDismiss = onDismiss,
    )

    PlaybackSpeedSelectorView(
        show = overlayView == OverlayView.PLAYBACK_SPEED,
        player = player,
    )

    VideoContentScaleSelectorView(
        show = overlayView == OverlayView.VIDEO_CONTENT_SCALE,
        videoContentScale = videoContentScale,
        onVideoContentScaleChanged = onVideoContentScaleChanged,
        onDismiss = onDismiss,
    )

    PlaylistView(
        show = overlayView == OverlayView.PLAYLIST,
        player = player,
        renamedVideoTitles = renamedVideoTitles,
    )

    MoreOptionsView(
        show = overlayView == OverlayView.MORE_OPTIONS,
        inlineActionCount = inlineActionCount,
        mediaInfo = mediaInfo,
        onOptionClick = onShowOverlay,
        onShare = onShare,
        onRename = onRename,
        onInfo = onInfo,
        onDismissInfo = onDismissInfo,
        sleepTimerActive = sleepTimerMinutes > 0,
        abLoop = abLoop,
        onAbRepeatClick = onAbRepeatClick,
        nightModeEnabled = nightMode.enabled,
        isMuted = isMuted,
        onMuteClick = onMuteClick,
        onScreenshot = onScreenshot,
        onPopup = onPopup,
    )
    PictureAdjustmentsView(
        show = overlayView == OverlayView.PICTURE,
        adjustments = videoAdjustments,
        showGamma = engine == PlaybackEngine.MPV,
        onChange = onVideoAdjustmentsChange,
        onSave = onSaveVideoAdjustments,
    )
    FrameStepView(
        show = overlayView == OverlayView.FRAME_STEP,
        player = player,
        onStep = onFrameStep,
    )
    BookmarksView(
        show = overlayView == OverlayView.BOOKMARKS,
        bookmarks = bookmarks,
        currentPositionMs = { player.currentPosition },
        onAdd = onAddBookmark,
        onJump = { bookmark ->
            player.seekTo(bookmark.positionMs)
            onDismiss()
        },
        onDelete = onDeleteBookmark,
    )
    NightModeView(
        show = overlayView == OverlayView.NIGHT_MODE,
        nightMode = nightMode,
        onChange = onNightModeChange,
        onSave = onSaveNightMode,
    )
    KidsLockView(
        show = overlayView == OverlayView.KIDS_LOCK,
        onLock = onKidsLock,
    )
    SleepTimerView(
        show = overlayView == OverlayView.SLEEP_TIMER,
        selectedMinutes = sleepTimerMinutes,
        endsAt = sleepTimerEndsAt,
        onSelect = onSleepTimerSelected,
    )

    TrimView(
        show = overlayView == OverlayView.TRIM,
        player = player,
        abLoop = abLoop,
    )
    CastView(
        show = overlayView == OverlayView.CAST,
        player = player,
        cast = rememberCastState(),
    )

    ChaptersView(
        show = overlayView == OverlayView.CHAPTERS,
        chapters = chapters,
        currentChapterIndex = currentChapterIndex,
        onChapterSelected = onChapterSelected,
    )
}

val Configuration.isPortrait: Boolean
    get() = orientation == Configuration.ORIENTATION_PORTRAIT

enum class OverlayView {
    DECODER_SELECTOR,
    AUDIO_SELECTOR,
    SUBTITLE_SELECTOR,
    PLAYBACK_SPEED,
    VIDEO_CONTENT_SCALE,
    PLAYLIST,
    CHAPTERS,
    MORE_OPTIONS,
    SLEEP_TIMER,
    NIGHT_MODE,
    KIDS_LOCK,
    PICTURE,
    FRAME_STEP,
    BOOKMARKS,
    ONLINE_SUBTITLES,
    AUDIO_EFFECTS,
    TRIM,
    CAST,
}
