package dev.anilbeesetti.nextplayer.core.media.dlna

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DlnaTest {

    private val server = MockWebServer()

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun ssdpAnswersGiveTheDescriptionUrlAndOtherPacketsAreIgnored() {
        val answer = "HTTP/1.1 200 OK\r\nCACHE-CONTROL: max-age=1800\r\n" +
            "LOCATION: http://192.168.1.5:8200/rootDesc.xml\r\n" +
            "USN: uuid:4d696e69-444c::urn:schemas-upnp-org:device:MediaServer:1\r\n\r\n"

        assertEquals(
            SsdpResponse(
                location = "http://192.168.1.5:8200/rootDesc.xml",
                uniqueName = "uuid:4d696e69-444c",
            ),
            parseSsdpResponse(answer),
        )
        assertNull(parseSsdpResponse(ssdpSearchMessage(UpnpDeviceType.MEDIA_SERVER)))
    }

    @Test
    fun deviceDescriptionResolvesRelativeControlUrls() {
        val device = parseDeviceDescription(
            fixture("description.xml"),
            location = "http://192.168.1.5:8200/rootDesc.xml",
        )

        assertEquals(
            "Living Room NAS",
            device?.friendlyName,
        )
        assertEquals(
            "http://192.168.1.5:8200/ctl/ContentDir",
            device?.service(UpnpServiceType.CONTENT_DIRECTORY)?.controlUrl,
        )
    }

    @Test
    fun browseListsFoldersAndMediaButNotPictures() {
        val page = parseBrowseResponse(
            browseResponse(
                fixture("browse-didl.xml"),
                returned = 3,
                total = 3,
            ),
        )

        assertEquals(
            listOf(
                DlnaEntry(
                    id = "64",
                    title = "Videos",
                    isFolder = true,
                ),
                DlnaEntry(
                    id = "64$1",
                    title = "Holiday & Friends",
                    isFolder = false,
                    url = "http://192.168.1.5:8200/MediaItems/22.mkv",
                    mimeType = "video/x-matroska",
                    durationMs = 5_430_500,
                ),
            ),
            page.entries,
        )
    }

    @Test
    fun browseAsksForEveryPage() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                browseResponse(
                    fixture("browse-didl.xml"),
                    returned = 3,
                    total = 6,
                ),
            ),
        )
        server.enqueue(
            MockResponse().setBody(
                browseResponse(
                    fixture("browse-didl.xml"),
                    returned = 3,
                    total = 6,
                ),
            ),
        )
        val directory = UpnpService(
            serviceType = "urn:schemas-upnp-org:service:ContentDirectory:1",
            controlUrl = server.url("/ctl/ContentDir").toString(),
        )

        val entries = browseContentDirectory(
            directory,
            DLNA_ROOT_ID,
        )

        assertEquals(
            4,
            entries.size,
        )
        val first = server.takeRequest()
        assertEquals(
            "\"urn:schemas-upnp-org:service:ContentDirectory:1#Browse\"",
            first.getHeader("SOAPACTION"),
        )
        assertTrue(first.body.readUtf8().contains("<StartingIndex>0</StartingIndex>"))
        assertTrue(
            server.takeRequest().body.readUtf8().contains("<StartingIndex>3</StartingIndex>"),
        )
    }

    @Test
    fun castingSetsTheUrlThenPlays() = runBlocking {
        server.enqueue(MockResponse())
        server.enqueue(MockResponse())
        val renderer = DlnaRenderer(
            UpnpDevice(
                friendlyName = "TV",
                deviceType = UpnpDeviceType.MEDIA_RENDERER,
                location = server.url("/desc.xml").toString(),
                services = listOf(
                    UpnpService(
                        serviceType = "urn:schemas-upnp-org:service:AVTransport:1",
                        controlUrl = server.url("/AVTransport/control").toString(),
                    ),
                ),
            ),
        )

        renderer.play(
            url = "http://192.168.1.9:4000/a&b.mp4",
            title = "Film",
            mimeType = "video/mp4",
            startMs = 0,
        )

        val setUri = server.takeRequest()
        assertTrue(setUri.getHeader("SOAPACTION")!!.endsWith("#SetAVTransportURI\""))
        assertTrue(
            setUri.body.readUtf8().contains(
                "<CurrentURI>http://192.168.1.9:4000/a&amp;b.mp4</CurrentURI>",
            ),
        )
        assertTrue(server.takeRequest().getHeader("SOAPACTION")!!.endsWith("#Play\""))
    }

    @Test
    fun durationsAndSeekTimesUseDlnaFormats() {
        assertEquals(
            5_430_500L,
            parseDlnaDuration("1:30:30.500"),
        )
        assertNull(parseDlnaDuration("90"))
        assertEquals(
            "01:30:30",
            5_430_500L.toDlnaTime(),
        )
    }

    private fun browseResponse(didl: String, returned: Int, total: Int): String =
        """<?xml version="1.0"?>""" +
            """<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/"><s:Body>""" +
            """<u:BrowseResponse """ +
            """xmlns:u="urn:schemas-upnp-org:service:ContentDirectory:1">""" +
            "<Result>${didl.xmlEscaped()}</Result>" +
            "<NumberReturned>$returned</NumberReturned><TotalMatches>$total</TotalMatches>" +
            "<UpdateID>1</UpdateID></u:BrowseResponse></s:Body></s:Envelope>"

    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResource("/dlna/$name")).readText()
}
