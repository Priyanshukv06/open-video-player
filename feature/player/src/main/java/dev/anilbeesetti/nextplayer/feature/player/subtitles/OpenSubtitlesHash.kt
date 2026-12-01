package dev.anilbeesetti.nextplayer.feature.player.subtitles

import android.content.Context
import android.net.Uri
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The hash covers the first and last 64 KiB of the file. */
internal const val HASH_CHUNK_SIZE = 64 * 1024

/**
 * OpenSubtitles' file hash: the file size plus every little-endian 64-bit word of the first and
 * last 64 KiB, as 16 hex digits. Files smaller than one chunk have no hash.
 */
internal fun openSubtitlesHash(size: Long, head: ByteArray, tail: ByteArray): String? {
    if (size < HASH_CHUNK_SIZE || head.size < HASH_CHUNK_SIZE || tail.size < HASH_CHUNK_SIZE) {
        return null
    }
    var hash = size
    listOf(
        head,
        tail,
    ).forEach { chunk ->
        val words = ByteBuffer.wrap(
            chunk,
            0,
            HASH_CHUNK_SIZE,
        ).order(ByteOrder.LITTLE_ENDIAN).asLongBuffer()
        while (words.hasRemaining()) hash += words.get()
    }
    return String.format(
        Locale.ROOT,
        "%016x",
        hash,
    )
}

/** Hash of a local video, or null for network streams and files that can't be read. */
internal suspend fun Context.openSubtitlesHash(uri: Uri): String? = withContext(Dispatchers.IO) {
    if (uri.scheme != "content" && uri.scheme != "file") return@withContext null
    runCatching {
        contentResolver.openFileDescriptor(
            uri,
            "r",
        )?.use { descriptor ->
            val size = descriptor.statSize
            if (size < HASH_CHUNK_SIZE) return@use null
            FileInputStream(descriptor.fileDescriptor).use { input ->
                val channel = input.channel
                val head = ByteBuffer.allocate(HASH_CHUNK_SIZE)
                channel.readFully(
                    head,
                    0,
                )
                val tail = ByteBuffer.allocate(HASH_CHUNK_SIZE)
                channel.readFully(
                    tail,
                    size - HASH_CHUNK_SIZE,
                )
                if (head.hasRemaining() || tail.hasRemaining()) return@use null
                openSubtitlesHash(
                    size = size,
                    head = head.array(),
                    tail = tail.array(),
                )
            }
        }
    }.getOrNull()
}

private fun FileChannel.readFully(buffer: ByteBuffer, start: Long) {
    var position = start
    while (buffer.hasRemaining()) {
        val read = read(
            buffer,
            position,
        )
        if (read <= 0) return
        position += read
    }
}
