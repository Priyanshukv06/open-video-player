package dev.anilbeesetti.nextplayer.core.media.dlna

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** UPnP device types the app looks for. */
object UpnpDeviceType {
    const val MEDIA_SERVER = "urn:schemas-upnp-org:device:MediaServer:1"
    const val MEDIA_RENDERER = "urn:schemas-upnp-org:device:MediaRenderer:1"
}

/** A device that answered an SSDP search, known by the URL of its description document. */
data class SsdpResponse(val location: String, val uniqueName: String)

/**
 * Asks the local network for devices of [searchTarget] and collects the answers that arrive
 * within [timeoutMs]. Each device appears once, however often it answers.
 */
suspend fun searchSsdp(searchTarget: String, timeoutMs: Long = SEARCH_TIME_MS): List<SsdpResponse> =
    withContext(Dispatchers.IO) {
        DatagramSocket().use { socket ->
            socket.soTimeout = RECEIVE_TIMEOUT_MS
            val message = ssdpSearchMessage(searchTarget).toByteArray()
            val group = InetAddress.getByName(SSDP_ADDRESS)
            // UDP can drop a packet; devices ignore repeats of a search they answered.
            repeat(SEARCH_REPEATS) {
                socket.send(
                    DatagramPacket(
                        message,
                        message.size,
                        group,
                        SSDP_PORT,
                    ),
                )
            }
            val found = linkedMapOf<String, SsdpResponse>()
            val buffer = ByteArray(RECEIVE_BUFFER_BYTES)
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline) {
                val packet = DatagramPacket(
                    buffer,
                    buffer.size,
                )
                try {
                    socket.receive(packet)
                } catch (_: SocketTimeoutException) {
                    continue
                }
                parseSsdpResponse(
                    String(
                        packet.data,
                        0,
                        packet.length,
                        Charsets.UTF_8,
                    ),
                )
                    ?.let {
                        found.putIfAbsent(
                            it.uniqueName,
                            it,
                        )
                    }
            }
            found.values.toList()
        }
    }

internal fun ssdpSearchMessage(searchTarget: String): String = listOf(
    "M-SEARCH * HTTP/1.1",
    "HOST: $SSDP_ADDRESS:$SSDP_PORT",
    "MAN: \"ssdp:discover\"",
    "MX: $SEARCH_WAIT_SECONDS",
    "ST: $searchTarget",
    "",
    "",
).joinToString(separator = "\r\n")

/** The device in an SSDP answer, or null for anything else, such as another phone's search. */
internal fun parseSsdpResponse(text: String): SsdpResponse? {
    val lines = text.split(
        "\r\n",
        "\n",
    )
    if (!lines.first().startsWith(
            "HTTP/1.1 200",
            ignoreCase = true,
        )
    ) {
        return null
    }
    val headers = lines.drop(1).mapNotNull { line ->
        val colon = line.indexOf(':').takeIf { it > 0 } ?: return@mapNotNull null
        line.substring(
            0,
            colon,
        ).trim().uppercase() to line.substring(colon + 1).trim()
    }.toMap()
    val location = headers["LOCATION"]?.takeIf { it.startsWith("http") } ?: return null
    return SsdpResponse(
        location = location,
        uniqueName = headers["USN"]?.substringBefore("::")?.takeIf { it.isNotBlank() } ?: location,
    )
}

private const val SSDP_ADDRESS = "239.255.255.250"
private const val SSDP_PORT = 1900
private const val SEARCH_WAIT_SECONDS = 2
private const val SEARCH_REPEATS = 2
private const val SEARCH_TIME_MS = 3_000L
private const val RECEIVE_TIMEOUT_MS = 300
private const val RECEIVE_BUFFER_BYTES = 2048
