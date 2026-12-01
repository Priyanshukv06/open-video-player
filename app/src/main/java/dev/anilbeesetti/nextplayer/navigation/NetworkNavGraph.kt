package dev.anilbeesetti.nextplayer.navigation

import android.content.Context
import android.content.Intent
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import dev.anilbeesetti.nextplayer.feature.network.navigation.addConnectionEntry
import dev.anilbeesetti.nextplayer.feature.network.navigation.mediaServersEntry
import dev.anilbeesetti.nextplayer.feature.network.navigation.navigateToAddConnection
import dev.anilbeesetti.nextplayer.feature.network.navigation.navigateToMediaServers
import dev.anilbeesetti.nextplayer.feature.network.navigation.navigateToNetworkBrowse
import dev.anilbeesetti.nextplayer.feature.network.navigation.networkBrowseEntry
import dev.anilbeesetti.nextplayer.feature.network.navigation.networkEntry
import dev.anilbeesetti.nextplayer.settings.navigation.navigateToSettings
import dev.anilbeesetti.nextplayer.youtube.YoutubeLinkActivity
import dev.anilbeesetti.nextplayer.youtube.YoutubeLinks

fun EntryProviderScope<NavKey>.networkNavGraph(context: Context, backStack: NavBackStack<NavKey>) {
    networkEntry(
        onAddConnection = { backStack.navigateToAddConnection() },
        onEditConnection = { id -> backStack.navigateToAddConnection(connectionId = id) },
        onOpenConnection = { id -> backStack.navigateToNetworkBrowse(connectionId = id) },
        onSettingsClick = backStack::navigateToSettings,
        onOpenMediaServers = backStack::navigateToMediaServers,
        onOpenStream = { uri ->
            if (YoutubeLinks.isYoutube(uri)) {
                context.startActivity(
                    Intent(
                        context,
                        YoutubeLinkActivity::class.java,
                    ).setData(uri),
                )
            } else {
                context.startPlayback(uri = uri)
            }
        },
    )

    addConnectionEntry(
        onNavigateUp = { backStack.removeLastIfNotRoot() },
    )
    mediaServersEntry(
        onNavigateUp = { backStack.removeLastIfNotRoot() },
        onPlayVideos = { uris, startUri ->
            context.startPlayback(
                uris = uris,
                startUri = startUri,
            )
        },
    )

    networkBrowseEntry(
        onNavigateUp = { backStack.removeLastIfNotRoot() },
        onPlayVideos = { uris, startUri ->
            context.startPlayback(
                uris = uris,
                startUri = startUri,
            )
        },
        onNavigateToFolder = { id, path ->
            backStack.navigateToNetworkBrowse(
                connectionId = id,
                path = path,
            )
        },
    )
}
