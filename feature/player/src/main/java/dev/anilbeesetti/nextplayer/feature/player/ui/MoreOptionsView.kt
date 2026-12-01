package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.MediaInfo
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.MediaInfoContent
import dev.anilbeesetti.nextplayer.core.ui.components.requestFocusUntilLanded
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.AbLoop
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerTopAction

@Composable
fun BoxScope.MoreOptionsView(
    show: Boolean,
    inlineActionCount: Int,
    mediaInfo: MediaInfo?,
    onOptionClick: (OverlayView) -> Unit,
    onShare: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onInfo: (() -> Unit)?,
    onDismissInfo: () -> Unit,
    sleepTimerActive: Boolean = false,
    abLoop: AbLoop = AbLoop(),
    onAbRepeatClick: () -> Unit = {},
    nightModeEnabled: Boolean = false,
    isMuted: Boolean = false,
    onMuteClick: () -> Unit = {},
    onScreenshot: () -> Unit = {},
    onPopup: () -> Unit = {},
) {
    val buttonsFocusRequester = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current
    val showingInfo = mediaInfo != null
    LaunchedEffect(
        show,
        showingInfo,
        inlineActionCount,
    ) {
        if (show && !showingInfo && inputModeManager.inputMode == InputMode.Keyboard) {
            buttonsFocusRequester.requestFocusUntilLanded()
        }
    }
    OverlayView(
        show = show,
        title = null,
    ) {
        AnimatedContent(
            targetState = mediaInfo,
            contentKey = { it != null },
            modifier = Modifier.fillMaxSize().clipToBounds(),
            transitionSpec = {
                val direction = if (targetState != null) {
                    SlideDirection.Start
                } else {
                    SlideDirection.End
                }
                val animation = tween<IntOffset>(
                    durationMillis = 220,
                    easing = FastOutSlowInEasing,
                )
                slideIntoContainer(
                    towards = direction,
                    animationSpec = animation,
                ) togetherWith slideOutOfContainer(
                    towards = direction,
                    animationSpec = animation,
                )
            },
            label = "More options",
        ) { info ->
            Column(modifier = Modifier.fillMaxSize()) {
                if (info != null) {
                    OverlayTitle(
                        title = info.video.displayName,
                        onBack = onDismissInfo,
                    )
                    MediaInfoContent(
                        mediaInfo = info,
                        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    )
                } else {
                    OverlayTitle(title = stringResource(R.string.more))
                    MoreOptionsButtons(
                        modifier = Modifier.focusRequester(buttonsFocusRequester).focusGroup(),
                        inlineActionCount = inlineActionCount,
                        onOptionClick = onOptionClick,
                        onShare = onShare,
                        onRename = onRename,
                        onInfo = onInfo,
                        sleepTimerActive = sleepTimerActive,
                        abLoop = abLoop,
                        onAbRepeatClick = onAbRepeatClick,
                        nightModeEnabled = nightModeEnabled,
                        isMuted = isMuted,
                        onMuteClick = onMuteClick,
                        onScreenshot = onScreenshot,
                        onPopup = onPopup,
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreOptionsButtons(
    modifier: Modifier,
    inlineActionCount: Int,
    onOptionClick: (OverlayView) -> Unit,
    onShare: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onInfo: (() -> Unit)?,
    sleepTimerActive: Boolean,
    abLoop: AbLoop,
    onAbRepeatClick: () -> Unit,
    nightModeEnabled: Boolean,
    isMuted: Boolean,
    onMuteClick: () -> Unit,
    onScreenshot: () -> Unit,
    onPopup: () -> Unit,
) {
    val trackOptions = PlayerTopAction.entries.drop(inlineActionCount)
    val minColumnWidth = 72.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val columnGap = 8.dp
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        val columns = ((maxWidth + columnGap) / (minColumnWidth + columnGap))
            .toInt()
            .coerceAtLeast(1)
            .coerceAtMost(4)
            .coerceAtMost(trackOptions.size + 3)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(columnGap),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = trackOptions,
                key = { it.labelRes },
            ) { option ->
                MoreOptionButton(
                    label = stringResource(option.labelRes),
                    painter = painterResource(option.iconRes),
                    onClick = { onOptionClick(option.overlay) },
                )
            }
            item(key = R.string.share) {
                MoreOptionButton(
                    label = stringResource(R.string.share),
                    painter = rememberVectorPainter(NextIcons.Share),
                    onClick = onShare,
                )
            }
            item(key = R.string.rename) {
                MoreOptionButton(
                    label = stringResource(R.string.rename),
                    painter = rememberVectorPainter(NextIcons.Edit),
                    onClick = onRename,
                )
            }
            item(key = R.string.info) {
                MoreOptionButton(
                    label = stringResource(R.string.info),
                    painter = rememberVectorPainter(NextIcons.Info),
                    onClick = onInfo,
                )
            }
            item(key = R.string.sleep_timer) {
                MoreOptionButton(
                    label = stringResource(
                        if (sleepTimerActive) R.string.sleep_timer_on else R.string.sleep_timer,
                    ),
                    painter = rememberVectorPainter(NextIcons.Timer),
                    onClick = { onOptionClick(OverlayView.SLEEP_TIMER) },
                )
            }
            item(key = R.string.ab_repeat) {
                MoreOptionButton(
                    label = stringResource(
                        when {
                            abLoop.startMs == null -> R.string.ab_repeat
                            abLoop.endMs == null -> R.string.ab_repeat_set_b
                            else -> R.string.ab_repeat_stop
                        },
                    ),
                    painter = rememberVectorPainter(NextIcons.Loop),
                    onClick = onAbRepeatClick,
                )
            }
            item(key = R.string.night_mode) {
                MoreOptionButton(
                    label = stringResource(
                        if (nightModeEnabled) R.string.night_mode_on else R.string.night_mode,
                    ),
                    painter = rememberVectorPainter(NextIcons.DarkMode),
                    onClick = { onOptionClick(OverlayView.NIGHT_MODE) },
                )
            }
            item(key = R.string.mute) {
                MoreOptionButton(
                    label = stringResource(if (isMuted) R.string.unmute else R.string.mute),
                    painter = rememberVectorPainter(
                        if (isMuted) NextIcons.VolumeUp else NextIcons.VolumeOff,
                    ),
                    onClick = onMuteClick,
                )
            }
            item(key = R.string.kids_lock) {
                MoreOptionButton(
                    label = stringResource(R.string.kids_lock),
                    painter = rememberVectorPainter(NextIcons.KidsLock),
                    onClick = { onOptionClick(OverlayView.KIDS_LOCK) },
                )
            }
            item(key = R.string.picture) {
                MoreOptionButton(
                    label = stringResource(R.string.picture),
                    painter = rememberVectorPainter(NextIcons.Picture),
                    onClick = { onOptionClick(OverlayView.PICTURE) },
                )
            }
            item(key = R.string.frame_step) {
                MoreOptionButton(
                    label = stringResource(R.string.frame_step),
                    painter = rememberVectorPainter(NextIcons.FrameStep),
                    onClick = { onOptionClick(OverlayView.FRAME_STEP) },
                )
            }
            item(key = R.string.bookmarks) {
                MoreOptionButton(
                    label = stringResource(R.string.bookmarks),
                    painter = rememberVectorPainter(NextIcons.Bookmark),
                    onClick = { onOptionClick(OverlayView.BOOKMARKS) },
                )
            }
            item(key = R.string.screenshot) {
                MoreOptionButton(
                    label = stringResource(R.string.screenshot),
                    painter = rememberVectorPainter(NextIcons.Screenshot),
                    onClick = onScreenshot,
                )
            }
            item(key = R.string.cast) {
                MoreOptionButton(
                    label = stringResource(R.string.cast),
                    painter = rememberVectorPainter(NextIcons.Cast),
                    onClick = { onOptionClick(OverlayView.CAST) },
                )
            }
            item(key = R.string.trim) {
                MoreOptionButton(
                    label = stringResource(R.string.trim),
                    painter = rememberVectorPainter(NextIcons.Trim),
                    onClick = { onOptionClick(OverlayView.TRIM) },
                )
            }
            item(key = R.string.popup_player) {
                MoreOptionButton(
                    label = stringResource(R.string.popup_player),
                    painter = rememberVectorPainter(NextIcons.PopOut),
                    onClick = onPopup,
                )
            }
        }
    }
}

@Composable
private fun MoreOptionButton(label: String, painter: Painter, onClick: (() -> Unit)?) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalIconButton(
            modifier = Modifier.tvFocusRing(),
            enabled = onClick != null,
            onClick = { onClick?.invoke() },
        ) {
            Icon(
                painter = painter,
                contentDescription = label,
            )
        }
        Text(
            text = label,
            modifier = Modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
    }
}
