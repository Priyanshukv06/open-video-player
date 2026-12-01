package dev.anilbeesetti.nextplayer.feature.player.service.engine

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioCapabilities
import dev.anilbeesetti.nextplayer.core.model.AudioEffects
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.VideoAdjustments
import dev.anilbeesetti.nextplayer.engine.mpv.MpvPlayer
import kotlin.math.roundToInt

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

    override fun seekSubtitleLine(forward: Boolean) =
        player.seekSubtitleLine(if (forward) 1 else -1)

    override fun setSubtitleLayout(offsetY: Float, textSize: Int) = player.setSubtitleLayout(
        position = (100 + offsetY * 100).roundToInt(),
        scale = textSize.toFloat() / PlayerPreferences.DEFAULT_SUBTITLE_TEXT_SIZE,
    )

    override fun release() = Unit
}

/** mpv's `audio-spdif` names for the encodings an output can take undecoded. */
private val MPV_SPDIF_CODECS = mapOf(
    C.ENCODING_AC3 to "ac3",
    C.ENCODING_E_AC3 to "eac3",
    C.ENCODING_DTS to "dts",
    C.ENCODING_DTS_HD to "dts-hd",
    C.ENCODING_DOLBY_TRUEHD to "truehd",
)

/** The codecs the current audio output accepts undecoded, as Media3 detects them. */
@UnstableApi
internal fun mpvPassthroughCodecs(context: Context): List<String> = AudioCapabilities
    .getCapabilities(
        context,
        AudioAttributes.DEFAULT,
        null,
    )
    .toMpvSpdifCodecs()

@UnstableApi
internal fun AudioCapabilities.toMpvSpdifCodecs(): List<String> =
    MPV_SPDIF_CODECS.filterKeys(::supportsEncoding).values.toList()
