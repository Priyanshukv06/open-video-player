package dev.anilbeesetti.nextplayer.feature.player.service.engine

import androidx.media3.common.C
import dev.anilbeesetti.nextplayer.core.model.AudioEffects
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import dev.anilbeesetti.nextplayer.core.model.VideoAdjustments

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

    /** Brightness, contrast, saturation, hue and, where [EngineCapability.VIDEO_GAMMA], gamma. */
    fun setVideoAdjustments(adjustments: VideoAdjustments)

    /** Pauses and shows the next or previous frame. */
    fun frameStep(forward: Boolean)

    /** Equalizer, bass boost and night audio. */
    fun setAudioEffects(effects: AudioEffects)

    /** Jumps to the start of the next or previous subtitle line. */
    fun seekSubtitleLine(forward: Boolean)

    /**
     * Moves subtitles the engine draws itself [offsetY] of the picture height from their usual
     * spot (negative is up) and sizes them for [textSize]. The app draws Media3's subtitles.
     */
    fun setSubtitleLayout(offsetY: Float, textSize: Int) = Unit

    fun release()
}

/** Optional features; the player UI hides the ones the active engine lacks. */
enum class EngineCapability {
    SKIP_SILENCE,
    DUAL_SUBTITLES,
    SHADERS,
    VIDEO_GAMMA,
}

val PlaybackEngine.capabilities: Set<EngineCapability>
    get() = when (this) {
        PlaybackEngine.MPV -> setOf(
            EngineCapability.DUAL_SUBTITLES,
            EngineCapability.SHADERS,
            EngineCapability.VIDEO_GAMMA,
        )

        else -> setOf(EngineCapability.SKIP_SILENCE)
    }

/** Audio delays beyond this are almost certainly typing mistakes. */
internal const val MAX_AUDIO_DELAY_MS = 60_000L
