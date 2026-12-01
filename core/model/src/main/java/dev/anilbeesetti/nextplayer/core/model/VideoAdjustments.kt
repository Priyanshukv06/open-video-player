package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

/** Picture adjustments from -100 to 100, where 0 leaves the video as it is. */
@Serializable
data class VideoAdjustments(
    val brightness: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0,
    val gamma: Int = 0,
    val hue: Int = 0,
) {
    val isDefault: Boolean
        get() = this == VideoAdjustments()

    companion object {
        const val MIN = -100
        const val MAX = 100
    }
}
