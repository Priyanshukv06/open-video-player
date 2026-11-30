package dev.anilbeesetti.nextplayer.feature.player.service.engine

import androidx.media3.common.C
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine

/**
 * Playback features that Media3's `Player` interface doesn't cover. Every engine implements them
 * its own way, so the service and its custom commands only talk to this interface.
 */
internal interface EngineExtensions {
    /** [PlaybackEngine.MEDIA3] or [PlaybackEngine.MPV]. */
    val engine: PlaybackEngine
    val capabilities: Set<EngineCapability>

    var subtitleDelayMs: Long
    var subtitleSpeed: Float

    /** Positive values play the audio later than the picture. */
    var audioDelayMs: Long
    var skipSilenceEnabled: Boolean
    val isVolumeGainSupported: Boolean

    /** Loudness boost in millibels; 0 turns it off. */
    var volumeGainMb: Int

    /** Loops the current item from [startMs] to [endMs]; [C.TIME_UNSET] clears the loop. */
    fun setAbLoop(startMs: Long, endMs: Long)

    fun release()
}

/** Optional features; the player UI hides the ones the active engine lacks. */
enum class EngineCapability {
    SKIP_SILENCE,
    DUAL_SUBTITLES,
    SHADERS,
}

val PlaybackEngine.capabilities: Set<EngineCapability>
    get() = when (this) {
        PlaybackEngine.MPV -> setOf(
            EngineCapability.DUAL_SUBTITLES,
            EngineCapability.SHADERS,
        )

        else -> setOf(EngineCapability.SKIP_SILENCE)
    }

/** Audio delays beyond this are almost certainly typing mistakes. */
internal const val MAX_AUDIO_DELAY_MS = 60_000L
