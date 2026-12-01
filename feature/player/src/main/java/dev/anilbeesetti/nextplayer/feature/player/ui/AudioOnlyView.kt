package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.listen
import coil3.compose.AsyncImage
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

/** Audio files have no picture, so show the cover and title instead of a black screen. */
@Composable
fun AudioOnlyView(player: Player, modifier: Modifier = Modifier) {
    var audioOnly by remember(player) { mutableStateOf(player.isAudioOnly()) }
    var metadata by remember(player) { mutableStateOf(player.mediaMetadata) }
    LaunchedEffect(player) {
        player.listen { events ->
            if (events.containsAny(
                    Player.EVENT_TRACKS_CHANGED,
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_MEDIA_METADATA_CHANGED,
                )
            ) {
                audioOnly = isAudioOnly()
                metadata = mediaMetadata
            }
        }
    }
    if (!audioOnly) return
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            Cover(metadata = metadata)
            Text(
                text = metadata.title?.toString().orEmpty(),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            metadata.artist?.let {
                Text(
                    text = it.toString(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
private fun Cover(metadata: MediaMetadata) {
    val model: Any? = metadata.artworkData ?: metadata.artworkUri
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .size(COVER_SIZE.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = NextIcons.Audio,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.6f),
            modifier = Modifier.size((COVER_SIZE / 2).dp),
        )
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private const val COVER_SIZE = 200

private fun Player.isAudioOnly(): Boolean {
    if (!isCommandAvailable(Player.COMMAND_GET_TRACKS)) return false
    val groups = currentTracks.groups
    return groups.any { it.type == C.TRACK_TYPE_AUDIO } &&
        groups.none { it.type == C.TRACK_TYPE_VIDEO }
}
