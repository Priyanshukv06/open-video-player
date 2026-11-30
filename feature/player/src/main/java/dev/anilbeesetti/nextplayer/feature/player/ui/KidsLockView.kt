package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import kotlinx.coroutines.delay

private const val UNLOCK_HOLD_MS = 3_000L
private const val LOCK_ICON_MS = 1_000L

/** Explains the unlock gesture before the kids lock goes on. */
@Composable
fun BoxScope.KidsLockView(show: Boolean, onLock: (pinScreen: Boolean) -> Unit) {
    OverlayView(
        show = show,
        title = stringResource(R.string.kids_lock),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.kids_lock_description),
                style = MaterialTheme.typography.bodyMedium,
            )
            FilledTonalButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onLock(false) },
            ) { Text(text = stringResource(R.string.kids_lock_start)) }
            FilledTonalButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onLock(true) },
            ) { Text(text = stringResource(R.string.kids_lock_start_pinned)) }
            Text(
                text = stringResource(R.string.kids_lock_pin_note),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/**
 * Takes every touch while the kids lock is on, so taps, swipes and pinches never reach the player.
 * Holding two fingers down for [UNLOCK_HOLD_MS] unlocks; a progress ring shows while they are held.
 */
@Composable
fun KidsLockOverlay(onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    val currentOnUnlock by rememberUpdatedState(onUnlock)
    var holding by remember { mutableStateOf(false) }
    var touchCount by remember { mutableIntStateOf(0) }
    var showLockIcon by remember { mutableStateOf(false) }
    LaunchedEffect(touchCount) {
        if (touchCount == 0) return@LaunchedEffect
        showLockIcon = true
        delay(LOCK_ICON_MS)
        showLockIcon = false
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    touchCount++
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        val pressed = event.changes.count { it.pressed }
                        if (pressed == 0) break
                        if (pressed < 2) continue
                        holding = true
                        val releasedEarly = withTimeoutOrNull(UNLOCK_HOLD_MS) {
                            while (true) {
                                val next = awaitPointerEvent()
                                next.changes.forEach { it.consume() }
                                if (next.changes.count { it.pressed } < 2) break
                            }
                            true
                        }
                        holding = false
                        if (releasedEarly == null) {
                            currentOnUnlock()
                            return@awaitEachGesture
                        }
                    }
                }
            },
    ) {
        AnimatedVisibility(
            visible = holding || showLockIcon,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .background(
                        color = Color.Black.copy(alpha = 0.5f),
                        shape = CircleShape,
                    ),
            ) {
                if (holding) {
                    val progress = remember { Animatable(0f) }
                    LaunchedEffect(Unit) {
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = UNLOCK_HOLD_MS.toInt(),
                                easing = LinearEasing,
                            ),
                        )
                    }
                    CircularProgressIndicator(
                        progress = { progress.value },
                        modifier = Modifier.fillMaxSize(),
                        color = Color.White,
                    )
                }
                Icon(
                    imageVector = NextIcons.Lock,
                    contentDescription = stringResource(R.string.kids_lock_on),
                    tint = Color.White,
                )
            }
        }
    }
}
