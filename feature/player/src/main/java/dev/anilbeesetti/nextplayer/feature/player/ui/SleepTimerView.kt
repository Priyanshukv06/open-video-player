package dev.anilbeesetti.nextplayer.feature.player.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R

private val SLEEP_TIMER_MINUTES = listOf(
    15,
    30,
    45,
    60,
    90,
    120,
)

/** Lets the user stop playback after a chosen time; the timer runs in the playback service. */
@Composable
fun BoxScope.SleepTimerView(
    show: Boolean,
    selectedMinutes: Int,
    endsAt: Long?,
    onSelect: (minutes: Int) -> Unit,
) {
    val context = LocalContext.current
    OverlayView(
        show = show,
        title = stringResource(R.string.sleep_timer),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .selectableGroup(),
        ) {
            if (endsAt != null && selectedMinutes > 0) {
                Text(
                    text = stringResource(
                        R.string.sleep_timer_stops_at,
                        DateFormat.getTimeFormat(context).format(endsAt),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            RadioButtonRow(
                selected = selectedMinutes <= 0,
                text = stringResource(R.string.sleep_timer_off),
                onClick = { onSelect(0) },
            )
            SLEEP_TIMER_MINUTES.forEach { minutes ->
                RadioButtonRow(
                    selected = selectedMinutes == minutes,
                    text = pluralStringResource(
                        R.plurals.sleep_timer_minutes,
                        minutes,
                        minutes,
                    ),
                    onClick = { onSelect(minutes) },
                )
            }
        }
    }
}
