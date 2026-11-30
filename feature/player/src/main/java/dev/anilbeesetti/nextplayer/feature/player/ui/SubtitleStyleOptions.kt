package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SubtitleColor
import dev.anilbeesetti.nextplayer.core.model.SubtitleEdgeStyle
import dev.anilbeesetti.nextplayer.core.ui.R

private const val MIN_TEXT_SIZE = 10
private const val MAX_TEXT_SIZE = 60
private const val TEXT_SIZE_STEP = 2

/** Quick subtitle styling inside the player; changes show on the video straight away. */
@Composable
internal fun SubtitleStyleOptions(
    preferences: PlayerPreferences,
    onChange: ((PlayerPreferences) -> PlayerPreferences) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.subtitle_style),
            style = MaterialTheme.typography.titleMedium,
        )
        if (preferences.useSystemCaptionStyle) {
            Text(
                text = stringResource(R.string.subtitle_style_system_note),
                style = MaterialTheme.typography.bodySmall,
            )
            return@Column
        }
        TextSizeRow(
            size = preferences.subtitleTextSize,
            onSizeChange = { size -> onChange { it.copy(subtitleTextSize = size) } },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SubtitleColor.entries.forEach { color ->
                ColorSwatch(
                    color = color,
                    selected = preferences.subtitleTextColor == color,
                    onClick = { onChange { it.copy(subtitleTextColor = color) } },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SubtitleEdgeStyle.entries.forEach { edge ->
                FilterChip(
                    selected = preferences.subtitleEdgeStyle == edge,
                    onClick = { onChange { it.copy(subtitleEdgeStyle = edge) } },
                    label = { Text(text = stringResource(edge.labelRes)) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = preferences.subtitleBackground,
                onClick = { onChange { it.copy(subtitleBackground = !it.subtitleBackground) } },
                label = { Text(text = stringResource(R.string.subtitle_style_background)) },
            )
            FilterChip(
                selected = preferences.subtitleTextBold,
                onClick = { onChange { it.copy(subtitleTextBold = !it.subtitleTextBold) } },
                label = { Text(text = stringResource(R.string.subtitle_style_bold)) },
            )
        }
        if (preferences.useNativeAssSubtitles) {
            Text(
                text = stringResource(R.string.subtitle_style_ass_note),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun TextSizeRow(size: Int, onSizeChange: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FilledTonalIconButton(
            onClick = { onSizeChange((size - TEXT_SIZE_STEP).coerceAtLeast(MIN_TEXT_SIZE)) },
            enabled = size > MIN_TEXT_SIZE,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_remove),
                contentDescription = null,
            )
        }
        Text(
            text = "${stringResource(R.string.size)}  $size",
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
        FilledTonalIconButton(
            onClick = { onSizeChange((size + TEXT_SIZE_STEP).coerceAtMost(MAX_TEXT_SIZE)) },
            enabled = size < MAX_TEXT_SIZE,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
            )
        }
    }
}

@Composable
private fun ColorSwatch(color: SubtitleColor, selected: Boolean, onClick: () -> Unit) {
    val name = stringResource(color.labelRes)
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(color.argb))
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray,
                shape = CircleShape,
            )
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = name },
    )
}

@get:StringRes
private val SubtitleEdgeStyle.labelRes: Int
    get() = when (this) {
        SubtitleEdgeStyle.OUTLINE -> R.string.subtitle_edge_outline
        SubtitleEdgeStyle.DROP_SHADOW -> R.string.subtitle_edge_shadow
        SubtitleEdgeStyle.NONE -> R.string.none
    }

@get:StringRes
private val SubtitleColor.labelRes: Int
    get() = when (this) {
        SubtitleColor.WHITE -> R.string.subtitle_color_white
        SubtitleColor.YELLOW -> R.string.subtitle_color_yellow
        SubtitleColor.CYAN -> R.string.subtitle_color_cyan
        SubtitleColor.GREEN -> R.string.subtitle_color_green
        SubtitleColor.ORANGE -> R.string.subtitle_color_orange
    }
