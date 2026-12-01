package dev.anilbeesetti.nextplayer.core.media.dlna

import java.io.IOException
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/** UPnP services the app talks to. */
object UpnpServiceType {
    const val CONTENT_DIRECTORY = "urn:schemas-upnp-org:service:ContentDirectory:"
    const val AV_TRANSPORT = "urn:schemas-upnp-org:service:AVTransport:"
}

data class UpnpService(val serviceType: String, val controlUrl: String)

/** A media server or TV, from its description document at [location]. */
data class UpnpDevice(
    val friendlyName: String,
    val deviceType: String,
    val location: String,
    val services: List<UpnpService>,
) {
    /** The service whose type starts with [type], which leaves out the version number. */
    fun service(type: String): UpnpService? =
        services.firstOrNull { it.serviceType.startsWith(type) }
}

/** Searches the network for devices of [deviceType] and reads each one's description. */
suspend fun discoverUpnpDevices(deviceType: String): List<UpnpDevice> =
    searchSsdp(deviceType).mapNotNull { response ->
        runCatching { fetchUpnpDevice(response.location) }.getOrNull()
    }

suspend fun fetchUpnpDevice(location: String): UpnpDevice? = withContext(Dispatchers.IO) {
    val connection = URL(location).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        if (connection.responseCode !in 200..299) return@withContext null
        parseDeviceDescription(
            xml = connection.inputStream.bufferedReader().use { it.readText() },
            location = location,
        )
    } finally {
        connection.disconnect()
    }
}

/** Reads the first device's name and type, and every service it or its sub-devices offer. */
internal fun parseDeviceDescription(xml: String, location: String): UpnpDevice? {
    var friendlyName: String? = null
    var deviceType: String? = null
    var urlBase: String? = null
    val services = mutableListOf<Pair<String, String>>()
    var serviceType: String? = null
    var controlUrl: String? = null
    xml.forEachElement { name, text ->
        when (name) {
            "friendlyName" -> if (friendlyName == null) friendlyName = text
            "deviceType" -> if (deviceType == null) deviceType = text
            "URLBase" -> urlBase = text
            "serviceType" -> serviceType = text
            "controlURL" -> controlUrl = text
        }
        val type = serviceType
        val control = controlUrl
        if (type != null && control != null) {
            services += type to control
            serviceType = null
            controlUrl = null
        }
    }
    val base = URL(urlBase?.takeIf { it.isNotBlank() } ?: location)
    return UpnpDevice(
        friendlyName = friendlyName ?: return null,
        deviceType = deviceType.orEmpty(),
        location = location,
        services = services.map { (type, control) ->
            UpnpService(
                serviceType = type,
                controlUrl = URL(
                    base,
                    control,
                ).toString(),
            )
        },
    )
}

/** Calls [action] of [service] with [arguments], already XML, and returns the SOAP response. */
internal suspend fun soapAction(service: UpnpService, action: String, arguments: String): String =
    withContext(Dispatchers.IO) {
        val body = """<?xml version="1.0" encoding="utf-8"?>""" +
            """<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" """ +
            """s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body>""" +
            """<u:$action xmlns:u="${service.serviceType}">$arguments</u:$action>""" +
            """</s:Body></s:Envelope>"""
        val connection = URL(service.controlUrl).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.doOutput = true
            connection.setRequestProperty(
                "Content-Type",
                "text/xml; charset=\"utf-8\"",
            )
            connection.setRequestProperty(
                "SOAPACTION",
                "\"${service.serviceType}#$action\"",
            )
            connection.outputStream.use { it.write(body.toByteArray()) }
            if (connection.responseCode !in 200..299) {
                throw IOException("$action failed with HTTP ${connection.responseCode}")
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

internal fun String.xmlEscaped(): String = this
    .replace(
        "&",
        "&amp;",
    )
    .replace(
        "<",
        "&lt;",
    )
    .replace(
        ">",
        "&gt;",
    )
    .replace(
        "\"",
        "&quot;",
    )
    .replace(
        "'",
        "&apos;",
    )

/**
 * Calls [onElement] for every element that holds text, with its name minus any namespace prefix.
 * Attributes go to [onStart] as the element opens.
 */
internal fun String.forEachElement(
    onStart: (name: String, attribute: (String) -> String?) -> Unit = { _, _ -> },
    onEnd: (name: String) -> Unit = {},
    onElement: (name: String, text: String) -> Unit,
) {
    val parser = XmlPullParserFactory.newInstance().newPullParser()
    parser.setInput(StringReader(this))
    var text = StringBuilder()
    while (true) {
        when (parser.next()) {
            XmlPullParser.START_TAG -> {
                text = StringBuilder()
                onStart(parser.name.substringAfter(':')) { wanted ->
                    (0 until parser.attributeCount)
                        .firstOrNull { parser.getAttributeName(it).substringAfter(':') == wanted }
                        ?.let(parser::getAttributeValue)
                }
            }

            XmlPullParser.TEXT -> text.append(parser.text)

            XmlPullParser.END_TAG -> {
                val name = parser.name.substringAfter(':')
                val value = text.toString().trim()
                if (value.isNotEmpty()) {
                    onElement(
                        name,
                        value,
                    )
                }
                text = StringBuilder()
                onEnd(name)
            }

            XmlPullParser.END_DOCUMENT -> return
        }
    }
}

private const val TIMEOUT_MS = 5_000
