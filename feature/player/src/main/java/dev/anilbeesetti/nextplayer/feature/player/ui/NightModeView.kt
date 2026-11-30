package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.NightMode

private const val MAX_DIM = 0.85f
private const val MAX_WARM_ALPHA = 0.35f
private val WarmTint = Color(0xFFFF9329)

/** Night mode settings; the levels change the overlay live and are saved when a slider is let go. */
@Composable
fun BoxScope.NightModeView(
    show: Boolean,
    nightMode: NightMode,
    onChange: (NightMode) -> Unit,
    onSave: () -> Unit,
) {
    OverlayView(
        show = show,
        title = stringResource(R.string.night_mode),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.night_mode_description),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = nightMode.enabled,
                        role = Role.Switch,
                        onValueChange = { onChange(nightMode.copy(enabled = it)) },
                    )
                    .padding(vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.night_mode),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = nightMode.enabled,
                    onCheckedChange = null,
                )
            }
            LevelSlider(
                label = R.string.night_mode_dim,
                value = nightMode.dim,
                enabled = nightMode.enabled,
                onValueChange = { onChange(nightMode.copy(dim = it)) },
                onValueChangeFinished = onSave,
            )
            LevelSlider(
                label = R.string.night_mode_warmth,
                value = nightMode.warmth,
                enabled = nightMode.enabled,
                onValueChange = { onChange(nightMode.copy(warmth = it)) },
                onValueChangeFinished = onSave,
            )
        }
    }
}

@Composable
private fun LevelSlider(
    @StringRes label: Int,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Column {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelLarge,
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            enabled = enabled,
        )
    }
}

/**
 * Darkens and warms everything drawn by the player window. It is an overlay rather than a video
 * filter, so it works the same on every engine and in picture-in-picture, and it never takes
 * touches.
 */
@Composable
fun NightModeOverlay(nightMode: NightMode, modifier: Modifier = Modifier) {
    if (!nightMode.enabled) return
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WarmTint.copy(alpha = nightMode.warmth.coerceIn(0f..1f) * MAX_WARM_ALPHA))
            .background(Color.Black.copy(alpha = nightMode.dim.coerceIn(0f..1f) * MAX_DIM)),
    )
}
