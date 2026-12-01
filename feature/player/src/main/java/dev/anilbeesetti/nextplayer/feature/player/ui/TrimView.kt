package dev.anilbeesetti.nextplayer.feature.player.ui

import android.widget.Toast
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.AbLoop
import dev.anilbeesetti.nextplayer.feature.player.utils.ClipKind
import dev.anilbeesetti.nextplayer.feature.player.utils.clipName
import dev.anilbeesetti.nextplayer.feature.player.utils.exportClip
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Saves part of the current file as a video clip or as M4A audio. The ends start at the A-B points
 * when set and follow the playback position when tapped. Saving goes on while the player is open,
 * even with this panel closed.
 */
@UnstableApi
@Composable
fun BoxScope.TrimView(show: Boolean, player: Player, abLoop: AbLoop) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var startMs by remember { mutableLongStateOf(0L) }
    var endMs by remember { mutableLongStateOf(0L) }
    var progress by remember { mutableStateOf<Int?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(show) {
        if (!show || job != null) return@LaunchedEffect
        startMs = abLoop.startMs ?: 0L
        endMs = abLoop.endMs ?: player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
    }
    val uri = player.currentMediaItem?.localConfiguration?.uri
    val isLocal = uri?.scheme == "content" || uri?.scheme == "file"

    fun save(kind: ClipKind) {
        val source = uri ?: return
        val name = clipName(
            title = player.mediaMetadata.title?.toString(),
            startMs = startMs,
            endMs = endMs,
        )
        job = scope.launch {
            progress = 0
            val folder = try {
                context.exportClip(
                    uri = source,
                    startMs = startMs,
                    endMs = endMs,
                    kind = kind,
                    name = name,
                    onProgress = { progress = it },
                )
            } finally {
                progress = null
                job = null
            }
            Toast.makeText(
                context,
                folder?.let {
                    context.getString(
                        R.string.clip_saved,
                        it,
                    )
                }
                    ?: context.getString(R.string.clip_failed),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    OverlayView(
        show = show,
        title = stringResource(R.string.trim),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ClipEnd(
                label = stringResource(
                    R.string.trim_start,
                    startMs.toFrameTime(),
                ),
                enabled = job == null,
                onSetToNow = { startMs = player.currentPosition },
            )
            ClipEnd(
                label = stringResource(
                    R.string.trim_end,
                    endMs.toFrameTime(),
                ),
                enabled = job == null,
                onSetToNow = { endMs = player.currentPosition },
            )
            val current = progress
            when {
                !isLocal -> Text(
                    text = stringResource(R.string.trim_local_only),
                    style = MaterialTheme.typography.bodyMedium,
                )

                current != null -> {
                    LinearProgressIndicator(
                        progress = { current / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(
                            R.string.saving_clip,
                            current,
                        ),
                    )
                    TextButton(onClick = { job?.cancel() }) {
                        Text(text = stringResource(R.string.cancel))
                    }
                }

                else -> {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = endMs > startMs,
                        onClick = { save(ClipKind.VIDEO) },
                    ) {
                        Text(text = stringResource(R.string.save_video_clip))
                    }
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = endMs > startMs,
                        onClick = { save(ClipKind.AUDIO) },
                    ) {
                        Text(text = stringResource(R.string.save_audio_clip))
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipEnd(label: String, enabled: Boolean, onSetToNow: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        FilledTonalButton(
            enabled = enabled,
            onClick = onSetToNow,
        ) {
            Text(text = stringResource(R.string.set_to_now))
        }
    }
}
