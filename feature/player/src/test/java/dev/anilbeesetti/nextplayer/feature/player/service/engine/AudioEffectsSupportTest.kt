package dev.anilbeesetti.nextplayer.feature.player.service.engine

import dev.anilbeesetti.nextplayer.core.model.AudioEffects
import dev.anilbeesetti.nextplayer.core.model.EqualizerPreset
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioEffectsSupportTest {

    private val rising = listOf(
        0,
        1,
        2,
        3,
        4,
        5,
        6,
        7,
        8,
        9,
    )

    @Test
    fun gainsMatchBandsAndClampOutsideTheRange() {
        assertEquals(
            0.0,
            interpolateGain(
                10.0,
                rising,
            ),
            0.0,
        )
        assertEquals(
            5.0,
            interpolateGain(
                1_000.0,
                rising,
            ),
            0.0,
        )
        assertEquals(
            9.0,
            interpolateGain(
                20_000.0,
                rising,
            ),
            0.0,
        )
    }

    @Test
    fun gainsBetweenBandsFollowALogScale() {
        // 707 Hz sits half way between 500 Hz and 1 kHz on a log scale.
        assertEquals(
            4.5,
            interpolateGain(
                707.1,
                rising,
            ),
            0.01,
        )
    }

    @Test
    fun neutralEffectsGiveNoMpvFilter() {
        assertEquals(
            "",
            AudioEffects().toMpvAudioFilter(),
        )
        assertEquals(
            "",
            AudioEffects(
                equalizerEnabled = false,
                bandGains = EqualizerPreset.ROCK.gains,
            ).toMpvAudioFilter(),
        )
    }

    @Test
    fun mpvFilterHasOneEqualizerPerChangedBandThenBassAndCompressor() {
        val gains = MutableList(10) { 0 }.apply {
            set(
                0,
                6,
            )
            set(
                9,
                -3,
            )
        }
        assertEquals(
            "lavfi=[equalizer=f=31:t=o:w=1:g=6,equalizer=f=16000:t=o:w=1:g=-3," +
                "bass=g=6:f=110," +
                "acompressor=threshold=0.05:ratio=4:attack=5:release=100:makeup=4]",
            AudioEffects(
                equalizerEnabled = true,
                bandGains = gains,
                bassBoost = 50,
                nightAudio = true,
            ).toMpvAudioFilter(),
        )
    }
}
