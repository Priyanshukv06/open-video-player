package dev.anilbeesetti.nextplayer.feature.player.service

import android.net.Uri
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Serves files from network shares to mpv over `http://127.0.0.1`, because mpv can't use the
 * app's SMB, FTP, SFTP and WebDAV clients or their saved logins. URLs carry a random token for
 * this session and support range requests, so mpv can seek.
 *
 * Requests for network shares are served one at a time: the share clients can't read two files
 * at once on one connection, and mpv closes its old request before it seeks.
 *
 * Casting binds it to [address] on the local network instead, so a TV can fetch files on this
 * device; the random token keeps other devices from fetching anything else.
 */
@UnstableApi
internal class MediaHttpBridge(
    private val dataSourceFactory: DataSource.Factory,
    private val address: InetAddress = InetAddress.getLoopbackAddress(),
) {

    private val token = UUID.randomUUID().toString()
    private val uris = ConcurrentHashMap<String, Uri>()
    private val mimeTypes = ConcurrentHashMap<String, String>()
    private val executor = Executors.newCachedThreadPool()
    private val readLock = Any()
    private var server: ServerSocket? = null

    /** A URL for [uri]; it keeps the file name so players can tell the format. */
    @Synchronized
    fun urlFor(uri: Uri, mimeType: String? = null): String {
        val socket = server ?: ServerSocket(
            0,
            BACKLOG,
            address,
        ).also { socket ->
            server = socket
            executor.execute { acceptLoop(socket) }
        }
        val id = uris.entries.firstOrNull { it.value == uri }?.key
            ?: UUID.randomUUID().toString().also { uris[it] = uri }
        mimeType?.let { mimeTypes[id] = it }
        val name = Uri.encode(uri.lastPathSegment ?: "media")
        return "http://${address.hostAddress}:${socket.localPort}/$token/$id/$name"
    }

    @Synchronized
    fun close() {
        runCatching { server?.close() }
        server = null
        uris.clear()
        executor.shutdownNow()
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (!socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (_: IOException) {
                break
            }
            executor.execute { client.use(::serve) }
        }
    }

    private fun serve(client: Socket) {
        val reader = client.getInputStream().bufferedReader(Charsets.ISO_8859_1)
        val request = reader.readLine()?.split(' ') ?: return
        val headers = generateSequence { reader.readLine()?.takeIf { it.isNotEmpty() } }.toList()
        val method = request.getOrNull(0)
        val segments = request.getOrNull(1)?.trimStart('/')?.split('/').orEmpty()
        val id = segments.takeIf { it.size >= 2 && it[0] == token }?.get(1)
        val uri = id?.let { uris[it] }
        val output = BufferedOutputStream(client.getOutputStream())
        if (uri == null || (method != "GET" && method != "HEAD")) {
            output.writeHead(
                "HTTP/1.1 404 Not Found",
                emptyList(),
            )
            return
        }
        val start = parseRangeStart(
            headers.firstOrNull {
                it.startsWith(
                    "Range:",
                    ignoreCase = true,
                )
            },
        )
        // Files on this device can be read by several requests at once; shares can't.
        val lock = if (uri.scheme == "content" || uri.scheme == "file") Any() else readLock
        synchronized(lock) {
            val source = dataSourceFactory.createDataSource()
            try {
                val remaining = source.open(
                    DataSpec.Builder()
                        .setUri(uri)
                        .setPosition(start)
                        .build(),
                )
                output.writeHead(
                    status = if (start > 0) "HTTP/1.1 206 Partial Content" else "HTTP/1.1 200 OK",
                    fields = responseFields(
                        start,
                        remaining,
                        mimeTypes[id] ?: DEFAULT_MIME_TYPE,
                    ),
                )
                if (method == "GET") {
                    copy(
                        source,
                        output,
                    )
                }
            } catch (e: IOException) {
                // The player closing its connection to seek lands here too.
                Log.d(
                    TAG,
                    "bridge request ended: ${e.message}",
                )
            } finally {
                runCatching { source.close() }
            }
        }
    }

    private fun responseFields(start: Long, remaining: Long, mimeType: String): List<String> =
        buildList {
            add("Accept-Ranges: bytes")
            add("Content-Type: $mimeType")
            // DLNA TVs look for these before they stream and seek in a file.
            add("transferMode.dlna.org: Streaming")
            add(
                "contentFeatures.dlna.org: DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=01700000000000000000000000000000",
            )
            if (remaining != C.LENGTH_UNSET.toLong()) {
                val total = start + remaining
                add("Content-Length: $remaining")
                if (start > 0) add("Content-Range: bytes $start-${total - 1}/$total")
            }
        }

    private fun copy(source: DataSource, output: OutputStream) {
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
            val read = source.read(
                buffer,
                0,
                buffer.size,
            )
            if (read == C.RESULT_END_OF_INPUT) break
            output.write(
                buffer,
                0,
                read,
            )
        }
        output.flush()
    }

    private fun OutputStream.writeHead(status: String, fields: List<String>) {
        val head = (listOf(status) + fields + "Connection: close").joinToString(
            separator = "\r\n",
            postfix = "\r\n\r\n",
        )
        write(head.toByteArray(Charsets.ISO_8859_1))
        flush()
    }

    private companion object {
        const val TAG = "MediaHttpBridge"
        const val BACKLOG = 8
        const val BUFFER_SIZE = 64 * 1024
        const val DEFAULT_MIME_TYPE = "application/octet-stream"
    }
}

/** The first byte asked for by a `Range: bytes=N-` header, or 0. */
internal fun parseRangeStart(header: String?): Long = header
    ?.substringAfter(
        delimiter = "bytes=",
        missingDelimiterValue = "",
    )
    ?.substringBefore('-')
    ?.trim()
    ?.toLongOrNull()
    ?.coerceAtLeast(0)
    ?: 0L
