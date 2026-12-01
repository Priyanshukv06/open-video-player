package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.VideoAdjustments
import dev.anilbeesetti.nextplayer.core.ui.R
import kotlin.math.roundToInt

/** Steps of 5 keep the sliders easy to hit and limit how often the video pipeline rebuilds. */
private const val SLIDER_STEPS = (VideoAdjustments.MAX - VideoAdjustments.MIN) / 5 - 1

/** Brightness, contrast, saturation, hue and (on mpv) gamma, applied live to the video. */
@Composable
fun BoxScope.PictureAdjustmentsView(
    show: Boolean,
    adjustments: VideoAdjustments,
    showGamma: Boolean,
    onChange: (VideoAdjustments) -> Unit,
    onSave: () -> Unit,
) {
    OverlayView(
        show = show,
        title = stringResource(R.string.picture),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AdjustmentSlider(
                label = R.string.picture_brightness,
                value = adjustments.brightness,
                onValueChange = { onChange(adjustments.copy(brightness = it)) },
                onValueChangeFinished = onSave,
            )
            AdjustmentSlider(
                label = R.string.picture_contrast,
                value = adjustments.contrast,
                onValueChange = { onChange(adjustments.copy(contrast = it)) },
                onValueChangeFinished = onSave,
            )
            AdjustmentSlider(
                label = R.string.picture_saturation,
                value = adjustments.saturation,
                onValueChange = { onChange(adjustments.copy(saturation = it)) },
                onValueChangeFinished = onSave,
            )
            if (showGamma) {
                AdjustmentSlider(
                    label = R.string.picture_gamma,
                    value = adjustments.gamma,
                    onValueChange = { onChange(adjustments.copy(gamma = it)) },
                    onValueChangeFinished = onSave,
                )
            }
            AdjustmentSlider(
                label = R.string.picture_hue,
                value = adjustments.hue,
                onValueChange = { onChange(adjustments.copy(hue = it)) },
                onValueChangeFinished = onSave,
            )
            if (!showGamma) {
                Text(
                    text = stringResource(R.string.picture_gamma_mpv_only),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                enabled = !adjustments.isDefault,
                onClick = {
                    onChange(VideoAdjustments())
                    onSave()
                },
            ) { Text(text = stringResource(R.string.reset)) }
        }
    }
}

@Composable
private fun AdjustmentSlider(
    @StringRes label: Int,
    value: Int,
    onValueChange: (Int) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = VideoAdjustments.MIN.toFloat()..VideoAdjustments.MAX.toFloat(),
            steps = SLIDER_STEPS,
        )
    }
}
