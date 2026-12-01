package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

/** Equalizer, bass boost and night audio, applied by whichever engine plays. */
@Serializable
data class AudioEffects(
    val equalizerEnabled: Boolean = false,
    val preset: EqualizerPreset = EqualizerPreset.FLAT,
    /** Gain in dB for each of [BAND_FREQUENCIES], from -[MAX_GAIN_DB] to [MAX_GAIN_DB]. */
    val bandGains: List<Int> = EqualizerPreset.FLAT.gains,
    /** Bass boost from 0 to 100. */
    val bassBoost: Int = 0,
    /** Dynamic range compression: quiet speech louder, loud scenes softer. */
    val nightAudio: Boolean = false,
) {
    /** Gains to apply, or none when the equalizer is off. */
    val activeGains: List<Int>
        get() = if (equalizerEnabled) bandGains else EqualizerPreset.FLAT.gains

    val isNeutral: Boolean
        get() = activeGains.all { it == 0 } && bassBoost == 0 && !nightAudio

    companion object {
        val BAND_FREQUENCIES = listOf(
            31,
            62,
            125,
            250,
            500,
            1_000,
            2_000,
            4_000,
            8_000,
            16_000,
        )
        const val MAX_GAIN_DB = 12
    }
}

/** Ten-band curves in dB, one per [AudioEffects.BAND_FREQUENCIES]. */
@Serializable
enum class EqualizerPreset(val gains: List<Int>) {
    FLAT(
        listOf(
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            0,
        ),
    ),
    BASS(
        listOf(
            6,
            5,
            4,
            2,
            0,
            0,
            0,
            0,
            0,
            0,
        ),
    ),
    TREBLE(
        listOf(
            0,
            0,
            0,
            0,
            0,
            1,
            3,
            4,
            5,
            6,
        ),
    ),
    VOCAL(
        listOf(
            -2,
            -2,
            -1,
            1,
            3,
            4,
            3,
            1,
            0,
            -1,
        ),
    ),
    ROCK(
        listOf(
            5,
            4,
            2,
            -1,
            -2,
            -1,
            1,
            3,
            4,
            5,
        ),
    ),
    POP(
        listOf(
            -1,
            1,
            3,
            4,
            3,
            0,
            -1,
            -1,
            1,
            2,
        ),
    ),
    JAZZ(
        listOf(
            3,
            2,
            1,
            2,
            -1,
            -1,
            0,
            1,
            2,
            3,
        ),
    ),
    CLASSICAL(
        listOf(
            4,
            3,
            2,
            1,
            -1,
            -1,
            0,
            2,
            3,
            4,
        ),
    ),

    /** The user's own curve. */
    CUSTOM(
        listOf(
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            0,
        ),
    ),
}
