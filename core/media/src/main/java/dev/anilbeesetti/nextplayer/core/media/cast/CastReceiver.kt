package dev.anilbeesetti.nextplayer.core.media.cast

/** A TV, speaker or Chromecast on the local network that plays a URL it is given. */
interface CastReceiver {
    val name: String

    /** Starts [url] at [startMs]; [title] and [mimeType] describe it to the receiver. */
    suspend fun play(url: String, title: String, mimeType: String, startMs: Long)

    suspend fun pause()

    suspend fun resume()

    suspend fun stop()

    /** Drops the connection, if the receiver keeps one. */
    fun close() = Unit
}
