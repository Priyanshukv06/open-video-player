package dev.anilbeesetti.nextplayer.feature.player.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.media.cast.Chromecast
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.state.CastState

/** Lists TVs and Chromecasts on the network, and controls the one playing. */
@UnstableApi
@Composable
fun BoxScope.CastView(show: Boolean, player: Player, cast: CastState) {
    val context = LocalContext.current
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) cast.search()
        }
    LaunchedEffect(show) {
        if (!show || cast.active != null) return@LaunchedEffect
        // Android 17 asks before apps reach other devices on the local network.
        if (Build.VERSION.SDK_INT >= 37 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_LOCAL_NETWORK,
            ) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permission.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        } else {
            cast.search()
        }
    }
    OverlayView(
        show = show,
        title = stringResource(R.string.cast),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val active = cast.active
            if (active != null) {
                Text(
                    text = stringResource(
                        R.string.cast_playing_on,
                        active.name,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = cast::togglePause,
                ) {
                    Text(
                        text = stringResource(if (cast.isPaused) R.string.play else R.string.pause),
                    )
                }
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = cast::stop,
                ) {
                    Text(text = stringResource(R.string.cast_stop))
                }
                return@Column
            }
            if (cast.isSearching) {
                Text(text = stringResource(R.string.cast_searching))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else if (cast.receivers.isEmpty()) {
                Text(
                    text = stringResource(R.string.cast_none_found),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            cast.receivers.forEach { receiver ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            cast.start(
                                receiver,
                                player,
                            )
                        }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(
                        imageVector = if (receiver is Chromecast) NextIcons.Cast else NextIcons.Tv,
                        contentDescription = null,
                    )
                    Text(
                        text = receiver.name,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (!cast.isSearching) {
                FilledTonalButton(onClick = cast::search) {
                    Text(text = stringResource(R.string.refresh))
                }
            }
        }
    }
}
