package dev.anilbeesetti.nextplayer.feature.player.ui

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.BuildConfig
import dev.anilbeesetti.nextplayer.feature.player.service.addSubtitleTrack
import dev.anilbeesetti.nextplayer.feature.player.subtitles.OnlineSubtitle
import dev.anilbeesetti.nextplayer.feature.player.subtitles.OpenSubtitlesClient
import dev.anilbeesetti.nextplayer.feature.player.subtitles.openSubtitlesHash
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** True when the build carries an OpenSubtitles API key (GitHub builds do, F-Droid builds not). */
val isOnlineSubtitleSearchAvailable: Boolean
    get() = BuildConfig.OPENSUBTITLES_API_KEY.isNotBlank()

/** Searches OpenSubtitles.com by file hash and title and adds the chosen file as a track. */
@Composable
fun BoxScope.OnlineSubtitlesView(
    show: Boolean,
    player: Player,
    defaultLanguages: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember { context.openSubtitlesClient() }
    var query by remember { mutableStateOf("") }
    var languages by remember { mutableStateOf(defaultLanguages) }
    var results by remember { mutableStateOf<List<OnlineSubtitle>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun search() {
        val uri = player.currentMediaItem?.localConfiguration?.uri ?: return
        busy = true
        message = null
        scope.launch {
            try {
                val found = client.search(
                    hash = context.openSubtitlesHash(uri),
                    query = query,
                    languages = languages.split(','),
                )
                results = found
                if (found.isEmpty()) message = context.getString(R.string.online_subtitles_none)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.message
            } finally {
                busy = false
            }
        }
    }

    fun download(subtitle: OnlineSubtitle) {
        busy = true
        message = null
        scope.launch {
            try {
                val file = context.saveOnlineSubtitle(
                    subtitle = subtitle,
                    bytes = client.download(subtitle),
                )
                (player as? MediaController)?.addSubtitleTrack(Uri.fromFile(file))
                Toast.makeText(
                    context,
                    R.string.online_subtitles_added,
                    Toast.LENGTH_SHORT,
                ).show()
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.message
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(show) {
        if (!show) return@LaunchedEffect
        query = player.mediaMetadata.title?.toString()?.substringBeforeLast('.').orEmpty()
        results = null
        message = null
    }

    OverlayView(
        show = show,
        title = stringResource(R.string.online_subtitles),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(text = stringResource(R.string.online_search_query)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = languages,
                onValueChange = { languages = it },
                label = { Text(text = stringResource(R.string.online_search_languages)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            FilledTonalButton(
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                onClick = ::search,
            ) { Text(text = stringResource(R.string.online_search_button)) }
            if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            message?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            results.orEmpty().forEach { subtitle ->
                OnlineSubtitleRow(
                    subtitle = subtitle,
                    enabled = !busy,
                    onClick = { download(subtitle) },
                )
            }
            Text(
                text = stringResource(R.string.online_subtitles_source),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OnlineSubtitleRow(subtitle: OnlineSubtitle, enabled: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                onClick = onClick,
            )
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = subtitle.release.ifBlank { subtitle.fileName },
            style = MaterialTheme.typography.titleSmall,
        )
        val details = buildList {
            add(subtitle.language.uppercase())
            add(
                pluralStringResource(
                    R.plurals.online_subtitles_download_count,
                    subtitle.downloadCount,
                    subtitle.downloadCount,
                ),
            )
            if (subtitle.hashMatch) add(stringResource(R.string.online_subtitles_hash_match))
        }
        Text(
            text = details.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun Context.openSubtitlesClient(): OpenSubtitlesClient {
    val version = runCatching {
        packageManager.getPackageInfo(
            packageName,
            0,
        ).versionName
    }.getOrNull() ?: "0"
    return OpenSubtitlesClient(
        apiKey = BuildConfig.OPENSUBTITLES_API_KEY,
        userAgent = "OpenVideoPlayer v$version",
    )
}

/** Downloads are kept, so the subtitle still loads the next time the video opens. */
private suspend fun Context.saveOnlineSubtitle(subtitle: OnlineSubtitle, bytes: ByteArray): File =
    withContext(Dispatchers.IO) {
        val dir = File(
            filesDir,
            "subtitles",
        ).apply { mkdirs() }
        val safeName = subtitle.fileName.replace(
            Regex("[^\\p{L}\\p{N} ._-]"),
            "_",
        )
        File(
            dir,
            "${subtitle.fileId}_$safeName",
        ).apply { writeBytes(bytes) }
    }
