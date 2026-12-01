package dev.anilbeesetti.nextplayer.feature.player.model

import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode

/** Player-service recovery state exposed to the controller while handling a decoder failure. */
enum class DecoderRecoveryStatus {
    NONE,
    RECOVERING,
    AWAITING_CONFIRMATION,
    FAILED,
}

enum class DecoderTrackType {
    VIDEO,
    AUDIO,
}

data class DecoderRecoveryState(
    val status: DecoderRecoveryStatus = DecoderRecoveryStatus.NONE,
    val trackType: DecoderTrackType? = null,
    val unsupportedMode: DecoderMode? = null,
)

/** Player-service state the controller mirrors: decoders, the active engine and the A-B loop. */
data class DecoderServiceState(
    val videoMode: DecoderMode? = null,
    val audioMode: DecoderMode? = null,
    val recoveryState: DecoderRecoveryState = DecoderRecoveryState(),
    val engine: PlaybackEngine = PlaybackEngine.MEDIA3,
    val abLoopStartMs: Long? = null,
    val abLoopEndMs: Long? = null,
    val engineSwitchedAutomatically: Boolean = false,
    /** The engine the user picked for this file; AUTO when the app chooses. */
    val engineChoice: PlaybackEngine = PlaybackEngine.AUTO,
)
