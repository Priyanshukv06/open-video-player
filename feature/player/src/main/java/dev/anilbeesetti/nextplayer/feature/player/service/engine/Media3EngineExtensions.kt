package dev.anilbeesetti.nextplayer.feature.player.service.engine

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.PlayerMessage
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleDelayMilliseconds
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleSpeed

/** Media3's side of [EngineExtensions]: ExoPlayer with NextLib's renderers. */
@UnstableApi
internal class Media3EngineExtensions(
    private val player: ExoPlayer,
    private val audioDelay: AudioDelay,
    private val isVolumeBoostEnabled: () -> Boolean,
) : EngineExtensions {

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentVolumeGain = 0
    private var abLoopMessage: PlayerMessage? = null

    private val listener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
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

    override fun release() {
        abLoopMessage?.cancel()
        abLoopMessage = null
        player.removeListener(listener)
        loudnessEnhancer?.release()
        loudnessEnhancer = null
    }
}

/** Audio delay shared between the service and the audio sink on the playback thread. */
internal class AudioDelay {
    @Volatile
    var delayUs: Long = 0
}

/** NextLib's renderers with an audio sink that can move the audio against the picture. */
@UnstableApi
internal class DelayedAudioRenderersFactory(context: Context, private val audioDelay: AudioDelay) :
    NextRenderersFactory(context) {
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
            sink = sink,
            audioDelay = audioDelay,
        )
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
