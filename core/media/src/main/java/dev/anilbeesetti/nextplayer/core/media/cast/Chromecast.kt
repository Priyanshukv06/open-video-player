package dev.anilbeesetti.nextplayer.core.media.cast

import android.annotation.SuppressLint
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

/**
 * A small Cast V2 sender. It starts Google's Default Media Receiver on a Chromecast and asks it to
 * play a URL. Cast V2 sends JSON inside protobuf frames over TLS; the frame has only a few fields,
 * so they are written by hand instead of with a protobuf library.
 *
 * Chromecasts present a self-signed certificate, so the connection accepts any certificate, as
 * other open Cast senders do. Only the URL being played crosses it.
 */
class Chromecast(
    override val name: String,
    val host: String,
    private val port: Int = DEFAULT_PORT,
) : CastReceiver {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val requestIds = AtomicInteger(1)
    private val pending = ConcurrentHashMap<Int, CompletableDeferred<JSONObject>>()
    private var socket: SSLSocket? = null
    private var output: OutputStream? = null
    private var transportId: String? = null
    private var mediaSessionId: Int? = null

    override suspend fun play(url: String, title: String, mimeType: String, startMs: Long) {
        connect()
        val app = launchMediaReceiver()
        val transport = app.getString("transportId")
        transportId = transport
        send(
            transport,
            NAMESPACE_CONNECTION,
            JSONObject().put(
                "type",
                "CONNECT",
            ),
        )
        val media = JSONObject()
            .put(
                "contentId",
                url,
            )
            .put(
                "contentType",
                mimeType,
            )
            .put(
                "streamType",
                "BUFFERED",
            )
            .put(
                "metadata",
                JSONObject().put(
                    "metadataType",
                    0,
                ).put(
                    "title",
                    title,
                ),
            )
        val status = request(
            destination = transport,
            namespace = NAMESPACE_MEDIA,
            message = JSONObject()
                .put(
                    "type",
                    "LOAD",
                )
                .put(
                    "sessionId",
                    app.getString("sessionId"),
                )
                .put(
                    "media",
                    media,
                )
                .put(
                    "autoplay",
                    true,
                )
                .put(
                    "currentTime",
                    startMs / 1000.0,
                ),
        )
        if (status.optString("type") != "MEDIA_STATUS") {
            throw IOException("$name refused the file: ${status.optString("type")}")
        }
        mediaSessionId = status.optJSONArray("status")?.optJSONObject(0)?.optInt("mediaSessionId")
    }

    override suspend fun pause() = mediaCommand("PAUSE")

    override suspend fun resume() = mediaCommand("PLAY")

    override suspend fun stop() = mediaCommand("STOP")

    override fun close() {
        scope.cancel()
        runCatching { socket?.close() }
        socket = null
        output = null
        pending.values.forEach { it.cancel() }
        pending.clear()
    }

    private suspend fun connect() = withContext(Dispatchers.IO) {
        if (socket?.isConnected == true) return@withContext
        val tls = SSLContext.getInstance("TLS")
        tls.init(
            null,
            arrayOf(AcceptAnyCertificate),
            SecureRandom(),
        )
        val connection = tls.socketFactory.createSocket(
            host,
            port,
        ) as SSLSocket
        connection.startHandshake()
        socket = connection
        output = connection.outputStream
        send(
            PLATFORM_RECEIVER,
            NAMESPACE_CONNECTION,
            JSONObject().put(
                "type",
                "CONNECT",
            ),
        )
        scope.launch { readLoop(DataInputStream(connection.inputStream)) }
        scope.launch {
            while (isActive) {
                delay(HEARTBEAT_MS)
                runCatching {
                    send(
                        PLATFORM_RECEIVER,
                        NAMESPACE_HEARTBEAT,
                        JSONObject().put(
                            "type",
                            "PING",
                        ),
                    )
                }
            }
        }
    }

    /** Launches the Default Media Receiver, or finds it running, and returns its app entry. */
    private suspend fun launchMediaReceiver(): JSONObject {
        var status = request(
            destination = PLATFORM_RECEIVER,
            namespace = NAMESPACE_RECEIVER,
            message = JSONObject().put(
                "type",
                "LAUNCH",
            ).put(
                "appId",
                DEFAULT_MEDIA_RECEIVER,
            ),
        )
        repeat(LAUNCH_POLLS) {
            status.runningMediaReceiver()?.let { return it }
            delay(LAUNCH_POLL_MS)
            status = request(
                destination = PLATFORM_RECEIVER,
                namespace = NAMESPACE_RECEIVER,
                message = JSONObject().put(
                    "type",
                    "GET_STATUS",
                ),
            )
        }
        throw IOException("$name didn't start the media receiver")
    }

    private fun JSONObject.runningMediaReceiver(): JSONObject? {
        val apps = optJSONObject("status")?.optJSONArray("applications") ?: return null
        return (0 until apps.length())
            .map(apps::getJSONObject)
            .firstOrNull {
                it.optString("appId") == DEFAULT_MEDIA_RECEIVER && it.has("transportId")
            }
    }

    private suspend fun mediaCommand(type: String) {
        val transport = transportId ?: return
        val session = mediaSessionId ?: return
        send(
            destination = transport,
            namespace = NAMESPACE_MEDIA,
            message = JSONObject()
                .put(
                    "type",
                    type,
                )
                .put(
                    "mediaSessionId",
                    session,
                )
                .put(
                    "requestId",
                    requestIds.getAndIncrement(),
                ),
        )
    }

    private suspend fun request(
        destination: String,
        namespace: String,
        message: JSONObject,
    ): JSONObject {
        val id = requestIds.getAndIncrement()
        val answer = CompletableDeferred<JSONObject>()
        pending[id] = answer
        try {
            send(
                destination,
                namespace,
                message.put(
                    "requestId",
                    id,
                ),
            )
            return withTimeout(REQUEST_TIMEOUT_MS) { answer.await() }
        } finally {
            pending.remove(id)
        }
    }

    private suspend fun send(destination: String, namespace: String, message: JSONObject) =
        withContext(Dispatchers.IO) {
            val frame = encodeCastMessage(
                source = SENDER,
                destination = destination,
                namespace = namespace,
                payload = message.toString(),
            )
            val stream = output ?: throw IOException("Not connected to $name")
            synchronized(stream) {
                stream.write(frame.size.toBigEndianBytes())
                stream.write(frame)
                stream.flush()
            }
        }

    private suspend fun readLoop(input: DataInputStream) {
        try {
            while (scope.isActive) {
                val frame = ByteArray(input.readInt())
                input.readFully(frame)
                val message = decodeCastMessage(frame) ?: continue
                val json = runCatching { JSONObject(message.payload) }.getOrNull() ?: continue
                when {
                    json.optString("type") == "PING" -> send(
                        message.source,
                        NAMESPACE_HEARTBEAT,
                        JSONObject().put(
                            "type",
                            "PONG",
                        ),
                    )

                    json.has("requestId") -> pending[json.optInt("requestId")]?.complete(json)
                }
            }
        } catch (_: Exception) {
            // A closed socket or a garbled frame ends the session either way.
            pending.values.forEach { it.completeExceptionally(IOException("$name disconnected")) }
        }
    }

    @SuppressLint(
        "CustomX509TrustManager",
        "TrustAllX509TrustManager",
    )
    private object AcceptAnyCertificate : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) =
            Unit

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) =
            Unit

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    companion object {
        const val DEFAULT_PORT = 8009
        const val SERVICE_TYPE = "_googlecast._tcp"
    }
}

internal data class CastMessage(
    val source: String,
    val destination: String,
    val namespace: String,
    val payload: String,
)

/** The protobuf `CastMessage` with a text payload: fields 1 to 6 of cast_channel.proto. */
internal fun encodeCastMessage(
    source: String,
    destination: String,
    namespace: String,
    payload: String,
): ByteArray {
    val out = ByteArrayOutputStream()
    out.writeVarintField(
        field = 1,
        value = 0,
    ) // protocol_version CASTV2_1_0
    out.writeStringField(
        field = 2,
        value = source,
    )
    out.writeStringField(
        field = 3,
        value = destination,
    )
    out.writeStringField(
        field = 4,
        value = namespace,
    )
    out.writeVarintField(
        field = 5,
        value = 0,
    ) // payload_type STRING
    out.writeStringField(
        field = 6,
        value = payload,
    )
    return out.toByteArray()
}

/** Reads a `CastMessage`; null for binary payloads, which the media receiver doesn't send. */
internal fun decodeCastMessage(bytes: ByteArray): CastMessage? {
    val strings = mutableMapOf<Int, String>()
    var index = 0
    fun readVarint(): Long {
        var result = 0L
        var shift = 0
        while (true) {
            val byte = bytes[index++].toInt()
            result = result or ((byte and 0x7F).toLong() shl shift)
            if (byte and 0x80 == 0) return result
            shift += 7
        }
    }
    while (index < bytes.size) {
        val key = readVarint().toInt()
        when (key and 0x7) {
            0 -> readVarint()

            2 -> {
                val length = readVarint().toInt()
                strings[key ushr 3] = String(
                    bytes,
                    index,
                    length,
                    Charsets.UTF_8,
                )
                index += length
            }

            else -> return null
        }
    }
    return CastMessage(
        source = strings[2] ?: return null,
        destination = strings[3] ?: return null,
        namespace = strings[4] ?: return null,
        payload = strings[6] ?: return null,
    )
}

private fun ByteArrayOutputStream.writeVarint(value: Long) {
    var remaining = value
    while (remaining and 0x7F.inv().toLong() != 0L) {
        write(((remaining and 0x7F) or 0x80).toInt())
        remaining = remaining ushr 7
    }
    write(remaining.toInt())
}

private fun ByteArrayOutputStream.writeVarintField(field: Int, value: Long) {
    writeVarint((field shl 3).toLong())
    writeVarint(value)
}

private fun ByteArrayOutputStream.writeStringField(field: Int, value: String) {
    val bytes = value.toByteArray(Charsets.UTF_8)
    writeVarint(((field shl 3) or 2).toLong())
    writeVarint(bytes.size.toLong())
    write(bytes)
}

private fun Int.toBigEndianBytes() = byteArrayOf(
    (this ushr 24).toByte(),
    (this ushr 16).toByte(),
    (this ushr 8).toByte(),
    toByte(),
)

private const val SENDER = "sender-0"
private const val PLATFORM_RECEIVER = "receiver-0"
private const val DEFAULT_MEDIA_RECEIVER = "CC1AD845"
private const val NAMESPACE_CONNECTION = "urn:x-cast:com.google.cast.tp.connection"
private const val NAMESPACE_HEARTBEAT = "urn:x-cast:com.google.cast.tp.heartbeat"
private const val NAMESPACE_RECEIVER = "urn:x-cast:com.google.cast.receiver"
private const val NAMESPACE_MEDIA = "urn:x-cast:com.google.cast.media"
private const val HEARTBEAT_MS = 5_000L
private const val REQUEST_TIMEOUT_MS = 10_000L
private const val LAUNCH_POLLS = 10
private const val LAUNCH_POLL_MS = 1_000L
