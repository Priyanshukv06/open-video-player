package dev.anilbeesetti.nextplayer.feature.player.subtitles

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OpenSubtitlesClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: OpenSubtitlesClient

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        client = OpenSubtitlesClient(
            apiKey = "testkey",
            userAgent = "OpenVideoPlayer v1",
            baseUrl = server.url("/api/v1/"),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun hashAddsSizeAndEveryWordOfBothChunks() {
        val head = ByteArray(HASH_CHUNK_SIZE)
        val tail = ByteArray(HASH_CHUNK_SIZE)
        ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN).putLong(
            0,
            0x10,
        )
        ByteBuffer.wrap(tail).order(ByteOrder.LITTLE_ENDIAN).putLong(
            8,
            0x01,
        )

        assertEquals(
            "0000000000020011",
            openSubtitlesHash(
                size = 0x20000,
                head = head,
                tail = tail,
            ),
        )
        assertNull(
            openSubtitlesHash(
                size = 100,
                head = ByteArray(100),
                tail = ByteArray(100),
            ),
        )
    }

    @Test
    fun searchSendsSortedLowercaseParametersAndPutsHashMatchesFirst() = runTest {
        server.enqueue(MockResponse().setBody(SEARCH_RESPONSE))

        val results = client.search(
            hash = "8E245D9679D31E12",
            query = "Big Buck Bunny",
            languages = listOf(
                "hi",
                "EN",
            ),
        )

        val request = server.takeRequest()
        assertEquals(
            "/api/v1/subtitles?languages=en,hi&moviehash=8e245d9679d31e12" +
                "&query=big%20buck%20bunny",
            request.path,
        )
        assertEquals(
            "testkey",
            request.getHeader("Api-Key"),
        )
        assertEquals(
            listOf(
                22L,
                11L,
            ),
            results.map { it.fileId },
        )
        assertTrue(results.first().hashMatch)
    }

    @Test
    fun downloadFollowsTheLinkTheApiReturns() = runTest {
        server.enqueue(
            MockResponse().setBody("""{"link": "${server.url("/file.srt")}", "remaining": 4}"""),
        )
        server.enqueue(MockResponse().setBody("1\n00:00:01,000 --> 00:00:02,000\nHello\n"))

        val bytes = client.download(
            OnlineSubtitle(
                fileId = 22,
                fileName = "movie.srt",
                language = "en",
                release = "",
                downloadCount = 0,
                hashMatch = true,
                hearingImpaired = false,
            ),
        )

        assertEquals(
            """{"file_id":22}""",
            server.takeRequest().body.readUtf8(),
        )
        assertTrue(String(bytes).contains("Hello"))
    }

    @Test
    fun quotaErrorsCarryTheApiMessage() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(406)
                .setBody("""{"message": "You have downloaded 5 subtitles"}"""),
        )

        val error = runCatching {
            client.search(
                hash = null,
                query = "x",
                languages = emptyList(),
            )
        }.exceptionOrNull()

        assertEquals(
            "You have downloaded 5 subtitles",
            error?.message,
        )
    }

    private companion object {
        val SEARCH_RESPONSE = """
            {"total_count": 2, "data": [
              {"id": "1", "attributes": {"language": "en", "download_count": 900,
                "release": "Other release", "moviehash_match": false,
                "files": [{"file_id": 11, "file_name": "other.srt"}]}},
              {"id": "2", "attributes": {"language": "en", "download_count": 10,
                "release": "Same release", "moviehash_match": true,
                "files": [{"file_id": 22, "file_name": "same.srt"}]}}
            ]}
        """.trimIndent()
    }
}
