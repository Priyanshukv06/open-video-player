package dev.anilbeesetti.nextplayer.core.media.cast

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import dev.anilbeesetti.nextplayer.core.media.dlna.DlnaRenderer
import dev.anilbeesetti.nextplayer.core.media.dlna.UpnpDeviceType
import dev.anilbeesetti.nextplayer.core.media.dlna.UpnpServiceType
import dev.anilbeesetti.nextplayer.core.media.dlna.discoverUpnpDevices
import kotlin.coroutines.resume
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Looks for DLNA TVs and Chromecasts at the same time and lists both. */
suspend fun discoverCastReceivers(context: Context): List<CastReceiver> = coroutineScope {
    val renderers = async {
        runCatching {
            discoverUpnpDevices(UpnpDeviceType.MEDIA_RENDERER)
                .filter { it.service(UpnpServiceType.AV_TRANSPORT) != null }
                .map(::DlnaRenderer)
        }.getOrDefault(emptyList())
    }
    val chromecasts =
        async { runCatching { discoverChromecasts(context) }.getOrDefault(emptyList()) }
    renderers.await() + chromecasts.await()
}

/** Finds Chromecasts through DNS-SD, the way the Cast SDK does, within [timeoutMs]. */
suspend fun discoverChromecasts(
    context: Context,
    timeoutMs: Long = DISCOVERY_TIME_MS,
): List<Chromecast> {
    val nsd = context.getSystemService(NsdManager::class.java) ?: return emptyList()
    val found = Channel<NsdServiceInfo>(Channel.UNLIMITED)
    val listener = object : NsdManager.DiscoveryListener {
        override fun onServiceFound(serviceInfo: NsdServiceInfo) {
            found.trySend(serviceInfo)
        }

        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
            found.close()
        }

        override fun onDiscoveryStarted(serviceType: String) = Unit

        override fun onDiscoveryStopped(serviceType: String) = Unit

        override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit

        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
    }
    nsd.discoverServices(
        Chromecast.SERVICE_TYPE,
        NsdManager.PROTOCOL_DNS_SD,
        listener,
    )
    val devices = mutableListOf<Chromecast>()
    try {
        withTimeoutOrNull(timeoutMs) {
            // Older Android versions resolve one service at a time.
            for (info in found) {
                nsd.resolve(info)?.toChromecast()?.let(devices::add)
            }
        }
    } finally {
        runCatching { nsd.stopServiceDiscovery(listener) }
    }
    return devices.distinctBy { it.host }
}

@Suppress("DEPRECATION")
private suspend fun NsdManager.resolve(info: NsdServiceInfo): NsdServiceInfo? =
    suspendCancellableCoroutine { continuation ->
        resolveService(
            info,
            object : NsdManager.ResolveListener {
                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    if (continuation.isActive) continuation.resume(serviceInfo)
                }

                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    if (continuation.isActive) continuation.resume(null)
                }
            },
        )
    }

@Suppress("DEPRECATION")
private fun NsdServiceInfo.toChromecast(): Chromecast? {
    val address = host?.hostAddress ?: return null
    // The TXT record's "fn" is the name people gave the device, such as "Living Room TV".
    val friendlyName = attributes["fn"]?.toString(Charsets.UTF_8)?.takeIf { it.isNotBlank() }
    return Chromecast(
        name = friendlyName ?: serviceName,
        host = address,
        port = port.takeIf { it > 0 } ?: Chromecast.DEFAULT_PORT,
    )
}

private const val DISCOVERY_TIME_MS = 4_000L
