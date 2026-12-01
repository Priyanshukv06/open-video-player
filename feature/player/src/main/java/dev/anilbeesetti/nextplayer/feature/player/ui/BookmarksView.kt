package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import dev.anilbeesetti.nextplayer.core.model.Bookmark
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import kotlinx.coroutines.delay

private const val POSITION_REFRESH_MS = 500L

/** Saved spots in the current video: add one at the current time, jump to or delete others. */
@Composable
fun BoxScope.BookmarksView(
    show: Boolean,
    bookmarks: List<Bookmark>,
    currentPositionMs: () -> Long,
    onAdd: (positionMs: Long) -> Unit,
    onJump: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
) {
    var positionMs by remember { mutableLongStateOf(currentPositionMs()) }
    LaunchedEffect(show) {
        while (show) {
            positionMs = currentPositionMs()
            delay(POSITION_REFRESH_MS)
        }
    }
    OverlayView(
        show = show,
        title = stringResource(R.string.bookmarks),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilledTonalButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onAdd(currentPositionMs()) },
            ) {
                Text(
                    text = stringResource(
                        R.string.add_bookmark,
                        positionMs.toFrameTime(),
                    ),
                )
            }
            if (bookmarks.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_bookmarks),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            bookmarks.forEach { bookmark ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onJump(bookmark) }
                        .padding(vertical = 4.dp),
                ) {
                    Text(
                        text = bookmark.label ?: bookmark.positionMs.toFrameTime(),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onDelete(bookmark) }) {
                        Icon(
                            imageVector = NextIcons.Delete,
                            contentDescription = stringResource(R.string.delete_bookmark),
                        )
                    }
                }
            }
        }
    }
}
