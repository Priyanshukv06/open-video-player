package dev.anilbeesetti.nextplayer.feature.player.service.engine

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.PlayerMessage
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import dev.anilbeesetti.nextplayer.core.model.AudioEffects
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import dev.anilbeesetti.nextplayer.core.model.VideoAdjustments
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleDelayMilliseconds
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleSpeed
import kotlin.math.roundToLong

/** Media3's side of [EngineExtensions]: ExoPlayer with NextLib's renderers. */
@UnstableApi
internal class Media3EngineExtensions(
    private val player: ExoPlayer,
    private val audioDelay: AudioDelay,
    private val isVolumeBoostEnabled: () -> Boolean,
    private val subtitleLines: SubtitleLines,
) : EngineExtensions {

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentVolumeGain = 0
    private var abLoopMessage: PlayerMessage? = null

    private val audioEffects = Media3AudioEffects()

    private val listener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            audioEffects.onAudioSessionIdChanged(audioSessionId)
            if (!isVolumeBoostEnabled()) return
            if (audioSessionId == C.AUDIO_SESSION_ID_UNSET) return
            try {
                loudnessEnhancer?.release()
                loudnessEnhancer = LoudnessEnhancer(audioSessionId)
                if (currentVolumeGain > 0) volumeGainMb = currentVolumeGain
            } catch (e: Exception) {
                e.printStackTrace()
                loudnessEnhancer = null
            }
        }
    }

    init {
        player.addListener(listener)
    }

    override val engine = PlaybackEngine.MEDIA3
    override val capabilities = engine.capabilities

    override var subtitleDelayMs: Long
        get() = player.subtitleDelayMilliseconds
        set(value) {
            player.subtitleDelayMilliseconds = value
        }

    override var subtitleSpeed: Float
        get() = player.subtitleSpeed
        set(value) {
            player.subtitleSpeed = value
        }

    override var audioDelayMs: Long
        get() = audioDelay.delayUs / 1000
        set(value) {
            audioDelay.delayUs = value.coerceIn(-MAX_AUDIO_DELAY_MS..MAX_AUDIO_DELAY_MS) * 1000
        }

    override var skipSilenceEnabled: Boolean
        get() = player.skipSilenceEnabled
        set(value) {
            player.skipSilenceEnabled = value
        }

    override val isVolumeGainSupported: Boolean
        get() = loudnessEnhancer != null

    override var volumeGainMb: Int
        get() = currentVolumeGain
        set(value) {
            val enhancer = loudnessEnhancer ?: return
            try {
                enhancer.setTargetGain(value)
                enhancer.enabled = value > 0
                currentVolumeGain = enhancer.targetGain.toInt()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

    // A message at B that seeks back to A, kept after delivery so the loop repeats.
    override fun setAbLoop(startMs: Long, endMs: Long) {
        abLoopMessage?.cancel()
        abLoopMessage = null
        if (startMs == C.TIME_UNSET || endMs == C.TIME_UNSET || endMs <= startMs) return
        val itemIndex = player.currentMediaItemIndex
        abLoopMessage = player.createMessage { _, _ ->
            player.seekTo(
                itemIndex,
                startMs,
            )
        }
            .setPosition(
                itemIndex,
                endMs,
            )
            .setLooper(Looper.getMainLooper())
            .setDeleteAfterDelivery(false)
            .send()
    }

    private var appliedAdjustments = VideoAdjustments()

    // Media3 has no gamma effect, so gamma is mpv only.
    override fun setVideoAdjustments(adjustments: VideoAdjustments) {
        if (adjustments == appliedAdjustments) return
        appliedAdjustments = adjustments
        player.setVideoEffects(
            buildList {
                if (adjustments.brightness != 0) add(Brightness(adjustments.brightness / 100f))
                if (adjustments.contrast != 0) add(Contrast(adjustments.contrast / 100f))
                if (adjustments.saturation != 0 || adjustments.hue != 0) {
                    add(
                        HslAdjustment.Builder()
                            .adjustSaturation(adjustments.saturation.toFloat())
                            .adjustHue(adjustments.hue * HUE_DEGREES_PER_STEP)
                            .build(),
                    )
                }
            },
        )
    }

    override fun setAudioEffects(effects: AudioEffects) = audioEffects.apply(effects)

    // Exact seeks of one frame; ExoPlayer draws the frame it lands on while paused.
    override fun frameStep(forward: Boolean) {
        val frameRate = player.videoFormat?.frameRate?.takeIf { it > 0f } ?: DEFAULT_FRAME_RATE
        val frameMs = (1000 / frameRate).roundToLong().coerceAtLeast(1L)
        val step = if (forward) frameMs else -frameMs
        player.pause()
        player.seekTo((player.currentPosition + step).coerceAtLeast(0L))
    }

    override fun seekSubtitleLine(forward: Boolean) {
        subtitleLines.target(forward)?.let(player::seekTo)
    }

    override fun release() {
        subtitleLines.release()
        abLoopMessage?.cancel()
        abLoopMessage = null
        player.removeListener(listener)
        audioEffects.release()
        loudnessEnhancer?.release()
        loudnessEnhancer = null
    }
}

private const val DEFAULT_FRAME_RATE = 30f

/** The -100..100 hue setting covers a full turn of the colour wheel, like mpv's. */
private const val HUE_DEGREES_PER_STEP = 1.8f

/** Audio delay shared between the service and the audio sink on the playback thread. */
internal class AudioDelay {
    @Volatile
    var delayUs: Long = 0
}

/**
 * NextLib's renderers with an audio sink that can move the audio against the picture, and that
 * decodes Dolby and DTS audio itself while [allowPassthrough] is false.
 */
@UnstableApi
internal class DelayedAudioRenderersFactory(
    context: Context,
    private val audioDelay: AudioDelay,
    private val allowPassthrough: () -> Boolean,
) : NextRenderersFactory(context) {
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink? = super.buildAudioSink(
        context,
        enableFloatOutput,
        enableAudioTrackPlaybackParams,
    )?.let { sink ->
        DelayedAudioSink(
            sink = PassthroughSwitchAudioSink(
                sink = sink,
                allowPassthrough = allowPassthrough,
            ),
            audioDelay = audioDelay,
        )
    }
}

/** Refusing encoded audio such as AC-3 or DTS makes the renderer decode it to PCM instead. */
@UnstableApi
internal class PassthroughSwitchAudioSink(
    sink: AudioSink,
    private val allowPassthrough: () -> Boolean,
) : ForwardingAudioSink(sink) {
    override fun supportsFormat(format: Format): Boolean =
        getFormatSupport(format) != AudioSink.SINK_FORMAT_UNSUPPORTED

    override fun getFormatSupport(format: Format): Int =
        if (format.sampleMimeType == MimeTypes.AUDIO_RAW || allowPassthrough()) {
            super.getFormatSupport(format)
        } else {
            AudioSink.SINK_FORMAT_UNSUPPORTED
        }
}

/**
 * The playback clock follows the position of the audio being heard. Reporting it ahead by the
 * delay makes video frames show that much earlier, which is the same as playing the audio later.
 */
@UnstableApi
private class DelayedAudioSink(sink: AudioSink, private val audioDelay: AudioDelay) :
    ForwardingAudioSink(sink) {
    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        val positionUs = super.getCurrentPositionUs(sourceEnded)
        if (positionUs == AudioSink.CURRENT_POSITION_NOT_SET) return positionUs
        return positionUs + audioDelay.delayUs
    }
}
