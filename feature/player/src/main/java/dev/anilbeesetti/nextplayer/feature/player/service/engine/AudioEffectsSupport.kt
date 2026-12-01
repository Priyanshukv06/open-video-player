package dev.anilbeesetti.nextplayer.feature.player.service.engine

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.media3.common.C
import dev.anilbeesetti.nextplayer.core.model.AudioEffects
import kotlin.math.ln
import kotlin.math.roundToInt

private const val TAG = "AudioEffects"
private const val MAX_BASS_DB = 12

/**
 * Android's equalizer, bass boost and (Android 9+) dynamics processing on ExoPlayer's audio
 * session. The ten-band curve is mapped onto however many bands the device's equalizer has.
 */
internal class Media3AudioEffects {
    private var sessionId = C.AUDIO_SESSION_ID_UNSET
    private var effects = AudioEffects()
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var dynamics: DynamicsProcessing? = null

    fun onAudioSessionIdChanged(audioSessionId: Int) {
        if (audioSessionId == sessionId) return
        release()
        sessionId = audioSessionId
        apply(effects)
    }

    fun apply(effects: AudioEffects) {
        this.effects = effects
        if (sessionId == C.AUDIO_SESSION_ID_UNSET) return
        runCatching {
            applyEqualizer(effects.activeGains)
            applyBassBoost(effects.bassBoost)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) applyNightAudio(effects.nightAudio)
        }.onFailure {
            Log.w(
                TAG,
                "audio effects unavailable",
                it,
            )
        }
    }

    private fun applyEqualizer(gains: List<Int>) {
        if (gains.all { it == 0 }) {
            equalizer?.enabled = false
            return
        }
        val eq = equalizer ?: Equalizer(
            0,
            sessionId,
        ).also { equalizer = it }
        val range = eq.bandLevelRange
        for (band in 0 until eq.numberOfBands) {
            val hz = eq.getCenterFreq(band.toShort()) / 1000.0
            val level = (
                interpolateGain(
                    hz,
                    gains,
                ) * 100
                ).roundToInt()
                .coerceIn(range[0].toInt()..range[1].toInt())
            eq.setBandLevel(
                band.toShort(),
                level.toShort(),
            )
        }
        eq.enabled = true
    }

    private fun applyBassBoost(strength: Int) {
        if (strength <= 0) {
            bassBoost?.enabled = false
            return
        }
        val boost = bassBoost ?: BassBoost(
            0,
            sessionId,
        ).also { bassBoost = it }
        if (boost.strengthSupported) boost.setStrength((strength * 10).coerceIn(0..1000).toShort())
        boost.enabled = true
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun applyNightAudio(enabled: Boolean) {
        if (!enabled) {
            dynamics?.enabled = false
            return
        }
        val processing = dynamics ?: DynamicsProcessing(
            0,
            sessionId,
            nightAudioConfig(),
        ).also { dynamics = it }
        processing.enabled = true
    }

    // One compressor band lifts quiet speech; the limiter keeps explosions from clipping.
    @RequiresApi(Build.VERSION_CODES.P)
    private fun nightAudioConfig(): DynamicsProcessing.Config = DynamicsProcessing.Config.Builder(
        DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
        2,
        false,
        0,
        true,
        1,
        false,
        0,
        true,
    ).build().apply {
        setMbcBandAllChannelsTo(
            0,
            DynamicsProcessing.MbcBand(
                true,
                20_000f,
                3f,
                80f,
                3f,
                -30f,
                6f,
                -90f,
                1f,
                0f,
                9f,
            ),
        )
        setLimiterAllChannelsTo(
            DynamicsProcessing.Limiter(
                true,
                true,
                0,
                1f,
                60f,
                10f,
                -2f,
                0f,
            ),
        )
    }

    fun release() {
        equalizer?.release()
        bassBoost?.release()
        dynamics?.release()
        equalizer = null
        bassBoost = null
        dynamics = null
    }
}

/** The curve's gain at [hz], interpolated between bands on a log-frequency scale. */
internal fun interpolateGain(hz: Double, gains: List<Int>): Double {
    val frequencies = AudioEffects.BAND_FREQUENCIES
    if (hz <= frequencies.first()) return gains.first().toDouble()
    if (hz >= frequencies.last()) return gains.last().toDouble()
    val upper = frequencies.indexOfFirst { it >= hz }
    val lower = upper - 1
    val position = (ln(hz) - ln(frequencies[lower].toDouble())) /
        (ln(frequencies[upper].toDouble()) - ln(frequencies[lower].toDouble()))
    return gains[lower] + position * (gains[upper] - gains[lower])
}

/** The same effects as an mpv `af` value built from FFmpeg filters; empty turns them off. */
internal fun AudioEffects.toMpvAudioFilter(): String {
    val filters = buildList {
        activeGains.forEachIndexed { index, gain ->
            if (gain !=
                0
            ) {
                add("equalizer=f=${AudioEffects.BAND_FREQUENCIES[index]}:t=o:w=1:g=$gain")
            }
        }
        if (bassBoost > 0) add("bass=g=${bassBoost * MAX_BASS_DB / 100}:f=110")
        if (nightAudio) add("acompressor=threshold=0.05:ratio=4:attack=5:release=100:makeup=4")
    }
    return if (filters.isEmpty()) "" else "lavfi=[${filters.joinToString(",")}]"
}
