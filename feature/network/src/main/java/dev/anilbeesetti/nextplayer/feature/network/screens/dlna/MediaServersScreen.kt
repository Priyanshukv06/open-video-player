package dev.anilbeesetti.nextplayer.feature.network.screens.dlna

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.media.dlna.DlnaEntry
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import java.util.Locale

@Composable
fun MediaServersScreen(viewModel: MediaServersViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MediaServersContent(
        state = state,
        onAction = viewModel::onAction,
    )
}

@Composable
internal fun MediaServersContent(
    state: MediaServersUiState,
    onAction: (MediaServersAction) -> Unit,
) {
    BackHandler { onAction(MediaServersAction.Back) }
    val title = state.path.lastOrNull()?.title ?: stringResource(R.string.media_servers)
    Scaffold(
        topBar = {
            NextTopAppBar(
                title = { Text(text = title) },
                navigationIcon = {
                    FilledTonalIconButton(onClick = { onAction(MediaServersAction.Back) }) {
                        Icon(
                            imageVector = NextIcons.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_up),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { onAction(MediaServersAction.Refresh) }) {
                        Icon(
                            imageVector = NextIcons.Refresh,
                            contentDescription = stringResource(R.string.refresh),
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val atServerList = state.path.isEmpty()
            val isEmpty = if (atServerList) state.servers.isEmpty() else state.entries.isEmpty()
            when {
                state.isLoading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                )

                isEmpty -> Text(
                    text = stringResource(
                        when {
                            state.failed -> R.string.media_server_failed
                            atServerList -> R.string.no_media_servers
                            else -> R.string.empty_media_folder
                        },
                    ),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                )

                atServerList -> LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(
                        items = state.servers,
                        key = { it.location },
                    ) { server ->
                        MediaRow(
                            icon = NextIcons.Dns,
                            title = server.friendlyName,
                            onClick = { onAction(MediaServersAction.OpenServer(server)) },
                        )
                    }
                }

                else -> LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(
                        items = state.entries,
                        key = { it.id },
                    ) { entry ->
                        MediaRow(
                            icon = entry.icon(),
                            title = entry.title,
                            detail = entry.durationMs?.let(::formatDuration),
                            onClick = { onAction(MediaServersAction.OpenEntry(entry)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    detail: String? = null,
) {
    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
            )
        },
        headlineContent = { Text(text = title) },
        supportingContent = detail?.let { { Text(text = it) } },
    )
}

private fun DlnaEntry.icon(): ImageVector = when {
    isFolder -> NextIcons.Folder
    mimeType?.startsWith("audio/") == true -> NextIcons.Audio
    else -> NextIcons.Video
}

private fun formatDuration(durationMs: Long): String {
    val seconds = durationMs / 1_000
    return if (seconds >= 3_600) {
        String.format(
            Locale.ROOT,
            "%d:%02d:%02d",
            seconds / 3_600,
            seconds / 60 % 60,
            seconds % 60,
        )
    } else {
        String.format(
            Locale.ROOT,
            "%d:%02d",
            seconds / 60,
            seconds % 60,
        )
    }
}
