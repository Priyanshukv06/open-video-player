package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.AudioEffects
import dev.anilbeesetti.nextplayer.core.model.EqualizerPreset
import dev.anilbeesetti.nextplayer.core.ui.R
import kotlin.math.roundToInt

/** Ten-band equalizer with presets, bass boost and night audio; changes play live. */
@Composable
fun BoxScope.AudioEffectsView(
    show: Boolean,
    effects: AudioEffects,
    onChange: (AudioEffects) -> Unit,
    onSave: () -> Unit,
) {
    fun update(transform: (AudioEffects) -> AudioEffects, save: Boolean) {
        onChange(transform(effects))
        if (save) onSave()
    }
    OverlayView(
        show = show,
        title = stringResource(R.string.audio_effects),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SwitchRow(
                label = R.string.equalizer,
                checked = effects.equalizerEnabled,
                onCheckedChange = { enabled ->
                    update(
                        { it.copy(equalizerEnabled = enabled) },
                        save = true,
                    )
                },
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EqualizerPreset.entries.filter { it != EqualizerPreset.CUSTOM }.forEach { preset ->
                    FilterChip(
                        selected = effects.equalizerEnabled && effects.preset == preset,
                        onClick = {
                            update(
                                {
                                    it.copy(
                                        equalizerEnabled = true,
                                        preset = preset,
                                        bandGains = preset.gains,
                                    )
                                },
                                save = true,
                            )
                        },
                        label = { Text(text = stringResource(preset.labelRes)) },
                    )
                }
            }
            AudioEffects.BAND_FREQUENCIES.forEachIndexed { band, frequency ->
                BandSlider(
                    label = frequency.toBandLabel(),
                    gain = effects.bandGains.getOrElse(band) { 0 },
                    enabled = effects.equalizerEnabled,
                    onGainChange = { gain ->
                        update(
                            {
                                it.copy(
                                    preset = EqualizerPreset.CUSTOM,
                                    bandGains = it.bandGains.toMutableList().apply {
                                        set(
                                            band,
                                            gain,
                                        )
                                    },
                                )
                            },
                            save = false,
                        )
                    },
                    onGainChangeFinished = onSave,
                )
            }
            Text(
                text = stringResource(R.string.bass_boost),
                style = MaterialTheme.typography.labelLarge,
            )
            Slider(
                value = effects.bassBoost.toFloat(),
                onValueChange = { value ->
                    update(
                        { it.copy(bassBoost = value.roundToInt()) },
                        save = false,
                    )
                },
                onValueChangeFinished = onSave,
                valueRange = 0f..100f,
                steps = 9,
            )
            SwitchRow(
                label = R.string.night_audio,
                description = R.string.night_audio_description,
                checked = effects.nightAudio,
                onCheckedChange = { enabled ->
                    update(
                        { it.copy(nightAudio = enabled) },
                        save = true,
                    )
                },
            )
        }
    }
}

@Composable
private fun SwitchRow(
    @StringRes label: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    @StringRes description: Int? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(vertical = 8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.titleMedium,
            )
            description?.let {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun BandSlider(
    label: String,
    gain: Int,
    enabled: Boolean,
    onGainChange: (Int) -> Unit,
    onGainChangeFinished: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(56.dp),
        )
        Slider(
            value = gain.toFloat(),
            onValueChange = { onGainChange(it.roundToInt()) },
            onValueChangeFinished = onGainChangeFinished,
            enabled = enabled,
            valueRange = -AudioEffects.MAX_GAIN_DB.toFloat()..AudioEffects.MAX_GAIN_DB.toFloat(),
            steps = AudioEffects.MAX_GAIN_DB * 2 - 1,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (gain > 0) "+$gain" else gain.toString(),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(32.dp),
        )
    }
}

private fun Int.toBandLabel(): String = if (this >= 1000) "${this / 1000} kHz" else "$this Hz"

private val EqualizerPreset.labelRes: Int
    get() = when (this) {
        EqualizerPreset.FLAT -> R.string.eq_preset_flat
        EqualizerPreset.BASS -> R.string.eq_preset_bass
        EqualizerPreset.TREBLE -> R.string.eq_preset_treble
        EqualizerPreset.VOCAL -> R.string.eq_preset_vocal
        EqualizerPreset.ROCK -> R.string.eq_preset_rock
        EqualizerPreset.POP -> R.string.eq_preset_pop
        EqualizerPreset.JAZZ -> R.string.eq_preset_jazz
        EqualizerPreset.CLASSICAL -> R.string.eq_preset_classical
        EqualizerPreset.CUSTOM -> R.string.eq_preset_custom
    }
