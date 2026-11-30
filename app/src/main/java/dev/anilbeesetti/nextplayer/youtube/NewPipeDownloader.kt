package dev.anilbeesetti.nextplayer.youtube

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException

/** Network layer NewPipe Extractor uses to talk to YouTube. */
internal class NewPipeDownloader(private val client: OkHttpClient) : Downloader() {

    override fun execute(request: Request): Response {
        val builder = okhttp3.Request.Builder()
            .url(request.url())
            .method(
                request.httpMethod(),
                request.dataToSend()?.toRequestBody(),
            )
            .header(
                "User-Agent",
                BROWSER_USER_AGENT,
            )
        request.headers().forEach { (name, values) ->
            builder.removeHeader(name)
            values.forEach {
                builder.addHeader(
                    name,
                    it,
                )
            }
        }
        client.newCall(builder.build()).execute().use { response ->
            if (response.code ==
                429
            ) {
                throw ReCaptchaException(
                    "YouTube asked for a captcha",
                    request.url(),
                )
            }
            return Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                response.body?.string(),
                response.request.url.toString(),
            )
        }
    }

    companion object {
        const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"
    }
}
