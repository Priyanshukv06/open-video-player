package dev.anilbeesetti.nextplayer.feature.network.screens.dlna

import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.media.dlna.DLNA_ROOT_ID
import dev.anilbeesetti.nextplayer.core.media.dlna.DlnaEntry
import dev.anilbeesetti.nextplayer.core.media.dlna.UpnpDevice
import dev.anilbeesetti.nextplayer.core.media.dlna.UpnpDeviceType
import dev.anilbeesetti.nextplayer.core.media.dlna.UpnpServiceType
import dev.anilbeesetti.nextplayer.core.media.dlna.browseContentDirectory
import dev.anilbeesetti.nextplayer.core.media.dlna.discoverUpnpDevices
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

/** Finds DLNA media servers on the network and walks their folders. */
@KoinViewModel
class MediaServersViewModel(@InjectedParam internal var output: Output) : ViewModel() {

    data class Output(
        val navigateUp: () -> Unit,
        val playVideos: (uris: List<Uri>, startUri: Uri) -> Unit,
    )

    private val stateInternal = MutableStateFlow(value = MediaServersUiState())
    val state: StateFlow<MediaServersUiState> = stateInternal.asStateFlow()

    private var loadJob: Job? = null

    init {
        search()
    }

    fun onAction(action: MediaServersAction) {
        when (action) {
            MediaServersAction.Refresh -> {
                val folder = stateInternal.value.path.lastOrNull()
                if (folder == null) search() else load(folder)
            }

            MediaServersAction.Back -> back()

            is MediaServersAction.OpenServer -> open(
                DlnaFolder(
                    server = action.server,
                    id = DLNA_ROOT_ID,
                    title = action.server.friendlyName,
                ),
            )

            is MediaServersAction.OpenEntry -> openEntry(action.entry)
        }
    }

    private fun search() {
        loadJob?.cancel()
        stateInternal.update {
            it.copy(
                isLoading = true,
                failed = false,
            )
        }
        loadJob = viewModelScope.launch {
            val servers = runCatching { discoverUpnpDevices(UpnpDeviceType.MEDIA_SERVER) }
                .getOrDefault(emptyList())
                .filter { it.service(UpnpServiceType.CONTENT_DIRECTORY) != null }
            stateInternal.update {
                it.copy(
                    servers = servers,
                    isLoading = false,
                )
            }
        }
    }

    private fun openEntry(entry: DlnaEntry) {
        val folder = stateInternal.value.path.lastOrNull() ?: return
        if (entry.isFolder) {
            open(
                folder.copy(
                    id = entry.id,
                    title = entry.title,
                ),
            )
            return
        }
        val url = entry.url ?: return
        // The folder's files play as a queue, starting with the one picked.
        val queue = stateInternal.value.entries.mapNotNull { it.url?.toUri() }
        output.playVideos(
            queue,
            url.toUri(),
        )
    }

    private fun open(folder: DlnaFolder) {
        stateInternal.update {
            it.copy(
                path = it.path + folder,
                entries = emptyList(),
            )
        }
        load(folder)
    }

    private fun back() {
        val path = stateInternal.value.path
        if (path.isEmpty()) {
            output.navigateUp()
            return
        }
        val remaining = path.dropLast(1)
        loadJob?.cancel()
        stateInternal.update {
            it.copy(
                path = remaining,
                entries = emptyList(),
                isLoading = false,
                failed = false,
            )
        }
        val previous = remaining.lastOrNull()
        if (previous != null) load(previous)
    }

    private fun load(folder: DlnaFolder) {
        val directory = folder.server.service(UpnpServiceType.CONTENT_DIRECTORY) ?: return
        loadJob?.cancel()
        stateInternal.update {
            it.copy(
                isLoading = true,
                failed = false,
            )
        }
        loadJob = viewModelScope.launch {
            val result = runCatching {
                browseContentDirectory(
                    directory,
                    folder.id,
                )
            }
            stateInternal.update {
                it.copy(
                    entries = result.getOrDefault(emptyList()),
                    isLoading = false,
                    failed = result.isFailure,
                )
            }
        }
    }
}

data class DlnaFolder(val server: UpnpDevice, val id: String, val title: String)

@Stable
data class MediaServersUiState(
    val servers: List<UpnpDevice> = emptyList(),
    /** The folders opened so far; empty while the server list shows. */
    val path: List<DlnaFolder> = emptyList(),
    val entries: List<DlnaEntry> = emptyList(),
    val isLoading: Boolean = false,
    val failed: Boolean = false,
)

sealed interface MediaServersAction {
    data object Refresh : MediaServersAction
    data object Back : MediaServersAction
    data class OpenServer(val server: UpnpDevice) : MediaServersAction
    data class OpenEntry(val entry: DlnaEntry) : MediaServersAction
}
