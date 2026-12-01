package dev.anilbeesetti.nextplayer.core.media.dlna

import dev.anilbeesetti.nextplayer.core.media.cast.CastReceiver
import java.util.Locale
import kotlinx.coroutines.delay

/** A TV or speaker that plays a URL through its UPnP AVTransport service. */
class DlnaRenderer(device: UpnpDevice) : CastReceiver {
    override val name: String = device.friendlyName

    private val transport = requireNotNull(device.service(UpnpServiceType.AV_TRANSPORT)) {
        "${device.friendlyName} has no AVTransport service"
    }

    override suspend fun play(url: String, title: String, mimeType: String, startMs: Long) {
        soapAction(
            service = transport,
            action = "SetAVTransportURI",
            arguments = "$INSTANCE<CurrentURI>${url.xmlEscaped()}</CurrentURI>" +
                "<CurrentURIMetaData>${didlMetadata(
                    url,
                    title,
                    mimeType,
                ).xmlEscaped()}" +
                "</CurrentURIMetaData>",
        )
        resume()
        if (startMs >= MIN_START_MS) {
            // Most TVs ignore a seek until the file has started.
            delay(SEEK_AFTER_START_MS)
            seek(startMs)
        }
    }

    override suspend fun resume() {
        soapAction(
            transport,
            "Play",
            "$INSTANCE<Speed>1</Speed>",
        )
    }

    override suspend fun pause() {
        soapAction(
            transport,
            "Pause",
            INSTANCE,
        )
    }

    override suspend fun stop() {
        soapAction(
            transport,
            "Stop",
            INSTANCE,
        )
    }

    suspend fun seek(positionMs: Long) {
        soapAction(
            service = transport,
            action = "Seek",
            arguments = "$INSTANCE<Unit>REL_TIME</Unit><Target>${positionMs.toDlnaTime()}</Target>",
        )
    }
}

internal fun didlMetadata(url: String, title: String, mimeType: String): String {
    val itemClass = if (mimeType.startsWith("audio/")) {
        "object.item.audioItem.musicTrack"
    } else {
        "object.item.videoItem"
    }
    return """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" """ +
        """xmlns:dc="http://purl.org/dc/elements/1.1/" """ +
        """xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/">""" +
        """<item id="0" parentID="-1" restricted="1">""" +
        """<dc:title>${title.xmlEscaped()}</dc:title><upnp:class>$itemClass</upnp:class>""" +
        """<res protocolInfo="http-get:*:$mimeType:*">${url.xmlEscaped()}</res>""" +
        """</item></DIDL-Lite>"""
}

/** `HH:MM:SS`, the time format of AVTransport's Seek. */
internal fun Long.toDlnaTime(): String {
    val seconds = coerceAtLeast(0L) / 1_000
    return String.format(
        Locale.ROOT,
        "%02d:%02d:%02d",
        seconds / 3_600,
        seconds / 60 % 60,
        seconds % 60,
    )
}

private const val INSTANCE = "<InstanceID>0</InstanceID>"
private const val MIN_START_MS = 5_000L
private const val SEEK_AFTER_START_MS = 2_000L
