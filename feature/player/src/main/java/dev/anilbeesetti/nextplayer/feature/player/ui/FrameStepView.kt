package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import java.util.Locale
import kotlinx.coroutines.delay

private const val POSITION_REFRESH_MS = 100L

/** Steps one frame at a time while paused; the time shows milliseconds to tell frames apart. */
@Composable
fun BoxScope.FrameStepView(show: Boolean, player: Player, onStep: (forward: Boolean) -> Unit) {
    var positionMs by remember { mutableLongStateOf(player.currentPosition) }
    LaunchedEffect(show) {
        if (!show) return@LaunchedEffect
        player.pause()
        while (true) {
            positionMs = player.currentPosition
            delay(POSITION_REFRESH_MS)
        }
    }
    OverlayView(
        show = show,
        title = stringResource(R.string.frame_step),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = positionMs.toFrameTime(),
                style = MaterialTheme.typography.headlineSmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                FilledTonalIconButton(
                    modifier = Modifier.size(64.dp),
                    onClick = { onStep(false) },
                ) {
                    Icon(
                        imageVector = NextIcons.ArrowBack,
                        contentDescription = stringResource(R.string.previous_frame),
                    )
                }
                FilledTonalIconButton(
                    modifier = Modifier.size(64.dp),
                    onClick = { onStep(true) },
                ) {
                    Icon(
                        imageVector = NextIcons.ArrowForward,
                        contentDescription = stringResource(R.string.next_frame),
                    )
                }
            }
        }
    }
}

/** `h:mm:ss.SSS`, or `mm:ss.SSS` under an hour. */
internal fun Long.toFrameTime(): String {
    val ms = coerceAtLeast(0L)
    val hours = ms / 3_600_000
    val minutes = ms / 60_000 % 60
    val seconds = ms / 1_000 % 60
    val millis = ms % 1_000
    return if (hours > 0) {
        String.format(
            Locale.ROOT,
            "%d:%02d:%02d.%03d",
            hours,
            minutes,
            seconds,
            millis,
        )
    } else {
        String.format(
            Locale.ROOT,
            "%02d:%02d.%03d",
            minutes,
            seconds,
            millis,
        )
    }
}
