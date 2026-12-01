package dev.anilbeesetti.nextplayer.feature.player.subtitles

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject

/** One downloadable subtitle file from a search. */
data class OnlineSubtitle(
    val fileId: Long,
    val fileName: String,
    val language: String,
    val release: String,
    val downloadCount: Int,
    val hashMatch: Boolean,
    val hearingImpaired: Boolean,
)

/** Thrown with a message the player can show as is. */
class OpenSubtitlesException(message: String) : IOException(message)

/**
 * Client for the OpenSubtitles.com REST API (api.opensubtitles.com/api/v1). Searches by file
 * hash and name, then downloads one file. The API key comes from the build; there is no sign-in
 * yet, so downloads count against the anonymous daily quota.
 */
class OpenSubtitlesClient(
    private val apiKey: String,
    private val userAgent: String,
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL.toHttpUrl(),
    private val httpClient: OkHttpClient = defaultHttpClient,
) {
    val isConfigured: Boolean get() = apiKey.isNotBlank()

    /** Hash matches come first: they are the same release as the video. */
    suspend fun search(
        hash: String?,
        query: String,
        languages: List<String>,
    ): List<OnlineSubtitle> = withContext(Dispatchers.IO) {
        // The API redirects unless parameters are lowercase and in alphabetical order.
        val url = baseUrl.newBuilder()
            .addPathSegment("subtitles")
            .apply {
                val codes = languages.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
                if (codes.isNotEmpty()) {
                    // Language codes are plain ASCII; the API wants literal commas.
                    addEncodedQueryParameter(
                        "languages",
                        codes.distinct().sorted().joinToString(","),
                    )
                }
                hash?.let {
                    addQueryParameter(
                        "moviehash",
                        it.lowercase(),
                    )
                }
                if (query.isNotBlank()) {
                    addQueryParameter(
                        "query",
                        query.trim().lowercase(),
                    )
                }
            }
            .build()
        val body = execute(request(url).get().build())
        parseSearch(JSONObject(body)).sortedWith(
            compareByDescending<OnlineSubtitle> { it.hashMatch }
                .thenByDescending { it.downloadCount },
        )
    }

    /** Downloads [subtitle] and returns its bytes. */
    suspend fun download(subtitle: OnlineSubtitle): ByteArray = withContext(Dispatchers.IO) {
        val linkBody = execute(
            request(baseUrl.newBuilder().addPathSegment("download").build())
                .post(
                    JSONObject().put(
                        "file_id",
                        subtitle.fileId,
                    ).toString().toRequestBody(JSON),
                )
                .build(),
        )
        val link = JSONObject(linkBody).optString("link").takeIf { it.isNotBlank() }
            ?: throw OpenSubtitlesException("OpenSubtitles gave no download link")
        httpClient.newCall(
            Request.Builder().url(link).header(
                "User-Agent",
                userAgent,
            ).build(),
        )
            .execute()
            .use { response ->
                if (!response.isSuccessful) throw response.toException()
                response.body?.bytes() ?: throw OpenSubtitlesException("Empty subtitle file")
            }
    }

    private fun request(url: HttpUrl): Request.Builder = Request.Builder()
        .url(url)
        .header(
            "Api-Key",
            apiKey,
        )
        .header(
            "User-Agent",
            userAgent,
        )
        .header(
            "Accept",
            "application/json",
        )

    private fun execute(request: Request): String = httpClient.newCall(request).execute().use {
        if (!it.isSuccessful) throw it.toException()
        it.body?.string().orEmpty()
    }

    private fun Response.toException(): OpenSubtitlesException {
        val message = runCatching { JSONObject(body?.string().orEmpty()).optString("message") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
        return OpenSubtitlesException(
            when (code) {
                401, 403 -> "OpenSubtitles rejected the app's API key"
                406, 429 -> message ?: "Daily OpenSubtitles download limit reached"
                else -> message ?: "OpenSubtitles error $code"
            },
        )
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.opensubtitles.com/api/v1/"
        private val JSON = "application/json".toMediaType()
        private val defaultHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(
                    15,
                    TimeUnit.SECONDS,
                )
                .readTimeout(
                    30,
                    TimeUnit.SECONDS,
                )
                .build()
        }
    }
}

internal fun parseSearch(root: JSONObject): List<OnlineSubtitle> {
    val data = root.optJSONArray("data") ?: return emptyList()
    return (0 until data.length()).flatMap { index ->
        val attributes = data.optJSONObject(index)?.optJSONObject("attributes")
            ?: return@flatMap emptyList()
        val files = attributes.optJSONArray("files") ?: JSONArray()
        (0 until files.length()).mapNotNull { fileIndex ->
            val file = files.optJSONObject(fileIndex) ?: return@mapNotNull null
            val fileId = file.optLong("file_id").takeIf { it > 0 } ?: return@mapNotNull null
            OnlineSubtitle(
                fileId = fileId,
                fileName = file.optString("file_name").ifBlank { "$fileId.srt" },
                language = attributes.optString("language"),
                release = attributes.optString("release"),
                downloadCount = attributes.optInt("download_count"),
                hashMatch = attributes.optBoolean("moviehash_match"),
                hearingImpaired = attributes.optBoolean("hearing_impaired"),
            )
        }
    }
}
