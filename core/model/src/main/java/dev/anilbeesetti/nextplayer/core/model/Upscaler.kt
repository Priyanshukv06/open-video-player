package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

/** GPU upscaling shaders, applied by the mpv engine. */
@Serializable
enum class Upscaler {
    OFF,

    /** Anime4K's fast CNN upscaler, for anime and cartoons. */
    ANIME4K,

    /** AMD FidelityFX Super Resolution 1, for any video. */
    FSR,
}
