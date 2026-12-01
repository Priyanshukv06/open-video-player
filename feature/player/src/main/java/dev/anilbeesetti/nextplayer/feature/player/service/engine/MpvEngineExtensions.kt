package dev.anilbeesetti.nextplayer.feature.player.service.engine

import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.model.AudioEffects
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import dev.anilbeesetti.nextplayer.core.model.VideoAdjustments
import dev.anilbeesetti.nextplayer.engine.mpv.MpvPlayer

/** mpv's side of [EngineExtensions]; mpv has every feature built in except skip silence. */
@UnstableApi
internal class MpvEngineExtensions(private val player: MpvPlayer) : EngineExtensions {
    override val engine = PlaybackEngine.MPV
    override val capabilities = engine.capabilities

    override var subtitleDelayMs: Long by player::subtitleDelayMs
    override var subtitleSpeed: Float by player::subtitleSpeed

    override var audioDelayMs: Long
        get() = player.audioDelayMs
        set(value) {
            player.audioDelayMs = value.coerceIn(-MAX_AUDIO_DELAY_MS..MAX_AUDIO_DELAY_MS)
        }

    override var skipSilenceEnabled: Boolean
        get() = false
        set(_) = Unit

    override val isVolumeGainSupported = true
    override var volumeGainMb: Int by player::volumeGainMb

    override fun setAbLoop(startMs: Long, endMs: Long) = player.setAbLoop(
        startMs = startMs,
        endMs = endMs,
    )

    override fun setVideoAdjustments(adjustments: VideoAdjustments) = player.setVideoAdjustments(
        brightness = adjustments.brightness,
        contrast = adjustments.contrast,
        saturation = adjustments.saturation,
        gamma = adjustments.gamma,
        hue = adjustments.hue,
    )

    override fun frameStep(forward: Boolean) = player.frameStep(forward)

    override fun setAudioEffects(effects: AudioEffects) =
        player.setAudioFilter(effects.toMpvAudioFilter())

    override fun release() = Unit
}
