package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

/**
 * The engine that plays a file. [AUTO] starts on Media3 and moves to mpv when Media3 can't play
 * the file; [MEDIA3] and [MPV] force one engine.
 */
@Serializable
enum class PlaybackEngine {
    AUTO,
    MEDIA3,
    MPV,
}
