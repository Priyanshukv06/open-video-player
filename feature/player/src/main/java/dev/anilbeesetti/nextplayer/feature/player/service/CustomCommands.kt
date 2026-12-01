package dev.anilbeesetti.nextplayer.feature.player.service

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import dev.anilbeesetti.nextplayer.core.model.AudioEffects
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import dev.anilbeesetti.nextplayer.core.model.Upscaler
import dev.anilbeesetti.nextplayer.core.model.VideoAdjustments
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderRecoveryState
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderRecoveryStatus
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderServiceState
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderTrackType
import kotlinx.coroutines.guava.await

enum class CustomCommands(val customAction: String) {
    ADD_SUBTITLE_TRACK(customAction = "ADD_SUBTITLE_TRACK"),
    ADD_AUDIO_TRACK(customAction = "ADD_AUDIO_TRACK"),
    SET_SKIP_SILENCE_ENABLED(customAction = "SET_SKIP_SILENCE_ENABLED"),
    GET_SKIP_SILENCE_ENABLED(customAction = "GET_SKIP_SILENCE_ENABLED"),
    SET_IS_SCRUBBING_MODE_ENABLED(customAction = "SET_IS_SCRUBBING_MODE_ENABLED"),
    GET_SUBTITLE_DELAY(customAction = "GET_SUBTITLE_DELAY"),
    SET_SUBTITLE_DELAY(customAction = "SET_SUBTITLE_DELAY"),
    GET_SUBTITLE_SPEED(customAction = "GET_SUBTITLE_SPEED"),
    SET_SUBTITLE_SPEED(customAction = "SET_SUBTITLE_SPEED"),
    STOP_PLAYER_SESSION(customAction = "STOP_PLAYER_SESSION"),
    START_BACKGROUND_PLAYBACK(customAction = "START_BACKGROUND_PLAYBACK"),
    IS_LOUDNESS_GAIN_SUPPORTED(customAction = "IS_LOUDNESS_GAIN_SUPPORTED"),
    SET_LOUDNESS_GAIN(customAction = "SET_LOUDNESS_GAIN"),
    GET_LOUDNESS_GAIN(customAction = "GET_LOUDNESS_GAIN"),
    SET_VIDEO_DECODER_MODE(customAction = "SET_VIDEO_DECODER_MODE"),
    SET_AUDIO_DECODER_MODE(customAction = "SET_AUDIO_DECODER_MODE"),
    TRY_DECODER_FALLBACK(customAction = "TRY_DECODER_FALLBACK"),
    SET_SLEEP_TIMER(customAction = "SET_SLEEP_TIMER"),
    SET_AB_LOOP(customAction = "SET_AB_LOOP"),
    GET_AUDIO_DELAY(customAction = "GET_AUDIO_DELAY"),
    SET_AUDIO_DELAY(customAction = "SET_AUDIO_DELAY"),
    SET_ENGINE(customAction = "SET_ENGINE"),
    SET_SURFACE_SIZE(customAction = "SET_SURFACE_SIZE"),
    GET_SECONDARY_SUBTITLE(customAction = "GET_SECONDARY_SUBTITLE"),
    SET_SECONDARY_SUBTITLE(customAction = "SET_SECONDARY_SUBTITLE"),
    SET_UPSCALER(customAction = "SET_UPSCALER"),
    SET_VIDEO_ADJUSTMENTS(customAction = "SET_VIDEO_ADJUSTMENTS"),
    FRAME_STEP(customAction = "FRAME_STEP"),
    SET_AUDIO_EFFECTS(customAction = "SET_AUDIO_EFFECTS"),
    SET_DEVICE_AUDIO_DELAY(customAction = "SET_DEVICE_AUDIO_DELAY"),
    SEEK_SUBTITLE_LINE(customAction = "SEEK_SUBTITLE_LINE"),
    SET_SUBTITLE_LAYOUT(customAction = "SET_SUBTITLE_LAYOUT"),
    SHOW_POPUP(customAction = "SHOW_POPUP"),
    ;

    val sessionCommand = SessionCommand(
        customAction,
        Bundle.EMPTY,
    )

    companion object {
        fun fromSessionCommand(sessionCommand: SessionCommand): CustomCommands? =
            entries.find { it.customAction == sessionCommand.customAction }

        fun asSessionCommands(): List<SessionCommand> = entries.map { it.sessionCommand }

        const val BACKGROUND_MEDIA_ITEMS_KEY = "background_media_items"
        const val BACKGROUND_START_INDEX_KEY = "background_start_index"
        const val BACKGROUND_START_POSITION_KEY = "background_start_position_ms"
        const val PLAYBACK_SPEED_KEY = "playback_speed"
        const val BACKGROUND_MEDIA_URI_KEY = "background_media_uri"
        const val BACKGROUND_POSITION_KEY = "background_position"
        const val BACKGROUND_DURATION_KEY = "background_duration"
        const val AUDIO_TRACK_URI_KEY = "audio_track_uri"
        const val SUBTITLE_TRACK_URI_KEY = "subtitle_track_uri"
        const val SKIP_SILENCE_ENABLED_KEY = "skip_silence_enabled"
        const val IS_SCRUBBING_MODE_ENABLED_KEY = "is_scrubbing_mode_enabled"
        const val SUBTITLE_DELAY_KEY = "subtitle_delay"
        const val SUBTITLE_SPEED_KEY = "subtitle_speed"
        const val LOUDNESS_GAIN_KEY = "loudness_gain"
        const val IS_LOUDNESS_GAIN_SUPPORTED_KEY = "is_loudness_gain_supported"
        const val VIDEO_DECODER_MODE_KEY = "video_decoder_mode"
        const val AUDIO_DECODER_MODE_KEY = "audio_decoder_mode"
        const val DECODER_RECOVERY_STATUS_KEY = "decoder_recovery_status"
        const val DECODER_RECOVERY_TRACK_TYPE_KEY = "decoder_recovery_track_type"
        const val UNSUPPORTED_DECODER_MODE_KEY = "unsupported_decoder_mode"
        const val SLEEP_TIMER_MINUTES_KEY = "sleep_timer_minutes"
        const val AB_LOOP_START_KEY = "ab_loop_start"
        const val AB_LOOP_END_KEY = "ab_loop_end"
        const val AUDIO_DELAY_KEY = "audio_delay"
        const val AUDIO_DEVICE_NAME_KEY = "audio_device_name"
        const val DEVICE_AUDIO_DELAY_KEY = "device_audio_delay"
        const val SUBTITLE_LINE_FORWARD_KEY = "subtitle_line_forward"
        const val SUBTITLE_OFFSET_Y_KEY = "subtitle_offset_y"
        const val SUBTITLE_TEXT_SIZE_KEY = "subtitle_text_size"
        const val ENGINE_KEY = "engine"
        const val ENGINE_SWITCHED_AUTOMATICALLY_KEY = "engine_switched_automatically"
        const val ENGINE_CHOICE_KEY = "engine_choice"
        const val SURFACE_WIDTH_KEY = "surface_width"
        const val SURFACE_HEIGHT_KEY = "surface_height"
        const val SECONDARY_SUBTITLE_KEY = "secondary_subtitle"
        const val UPSCALER_KEY = "upscaler"
        const val VIDEO_ADJUSTMENTS_KEY = "video_adjustments"
        const val FRAME_STEP_FORWARD_KEY = "frame_step_forward"
        const val EQUALIZER_ENABLED_KEY = "equalizer_enabled"
        const val EQUALIZER_GAINS_KEY = "equalizer_gains"
        const val BASS_BOOST_KEY = "bass_boost"
        const val NIGHT_AUDIO_KEY = "night_audio"
    }
}

fun MediaController.setSleepTimer(minutes: Int) {
    sendCustomCommand(
        CustomCommands.SET_SLEEP_TIMER.sessionCommand,
        Bundle().apply {
            putInt(
                CustomCommands.SLEEP_TIMER_MINUTES_KEY,
                minutes,
            )
        },
    )
}

/** Loops between the two positions; pass `C.TIME_UNSET` for both to stop looping. */
fun MediaController.setAbLoop(startMs: Long, endMs: Long) {
    sendCustomCommand(
        CustomCommands.SET_AB_LOOP.sessionCommand,
        Bundle().apply {
            putLong(
                CustomCommands.AB_LOOP_START_KEY,
                startMs,
            )
            putLong(
                CustomCommands.AB_LOOP_END_KEY,
                endMs,
            )
        },
    )
}

suspend fun MediaController.addAudioTrack(uri: Uri): Boolean {
    val args = Bundle().apply {
        putString(
            CustomCommands.AUDIO_TRACK_URI_KEY,
            uri.toString(),
        )
    }
    return sendCustomCommand(
        CustomCommands.ADD_AUDIO_TRACK.sessionCommand,
        args,
    ).await().resultCode == SessionResult.RESULT_SUCCESS
}

fun MediaController.addSubtitleTrack(uri: Uri) {
    val args = Bundle().apply {
        putString(
            CustomCommands.SUBTITLE_TRACK_URI_KEY,
            uri.toString(),
        )
    }
    sendCustomCommand(
        CustomCommands.ADD_SUBTITLE_TRACK.sessionCommand,
        args,
    )
}

suspend fun MediaController.setSkipSilenceEnabled(enabled: Boolean) {
    val args = Bundle().apply {
        putBoolean(
            CustomCommands.SKIP_SILENCE_ENABLED_KEY,
            enabled,
        )
    }
    sendCustomCommand(
        CustomCommands.SET_SKIP_SILENCE_ENABLED.sessionCommand,
        args,
    ).await()
}

fun MediaController.setMediaControllerIsScrubbingModeEnabled(enabled: Boolean) {
    val args = Bundle().apply {
        putBoolean(
            CustomCommands.IS_SCRUBBING_MODE_ENABLED_KEY,
            enabled,
        )
    }
    sendCustomCommand(
        CustomCommands.SET_IS_SCRUBBING_MODE_ENABLED.sessionCommand,
        args,
    )
}

suspend fun MediaController.getSkipSilenceEnabled(): Boolean {
    val result = sendCustomCommand(
        CustomCommands.GET_SKIP_SILENCE_ENABLED.sessionCommand,
        Bundle.EMPTY,
    )
    return result.await().extras.getBoolean(
        CustomCommands.SKIP_SILENCE_ENABLED_KEY,
        false,
    )
}

fun MediaController.setSubtitleDelayMilliseconds(delayMillis: Long) {
    val args = Bundle().apply {
        putLong(
            CustomCommands.SUBTITLE_DELAY_KEY,
            delayMillis,
        )
    }
    sendCustomCommand(
        CustomCommands.SET_SUBTITLE_DELAY.sessionCommand,
        args,
    )
}

suspend fun MediaController.getSubtitleDelayMilliseconds(): Long {
    val result = sendCustomCommand(
        CustomCommands.GET_SUBTITLE_DELAY.sessionCommand,
        Bundle.EMPTY,
    )
    return result.await().extras.getLong(
        CustomCommands.SUBTITLE_DELAY_KEY,
        0L,
    )
}

fun MediaController.setSubtitleSpeed(speed: Float) {
    val args = Bundle().apply {
        putFloat(
            CustomCommands.SUBTITLE_SPEED_KEY,
            speed,
        )
    }
    sendCustomCommand(
        CustomCommands.SET_SUBTITLE_SPEED.sessionCommand,
        args,
    )
}

suspend fun MediaController.getSubtitleSpeed(): Float {
    val result = sendCustomCommand(
        CustomCommands.GET_SUBTITLE_SPEED.sessionCommand,
        Bundle.EMPTY,
    )
    return result.await().extras.getFloat(
        CustomCommands.SUBTITLE_SPEED_KEY,
        1f,
    )
}

fun MediaController.setAudioDelayMilliseconds(delayMillis: Long) {
    sendCustomCommand(
        CustomCommands.SET_AUDIO_DELAY.sessionCommand,
        Bundle().apply {
            putLong(
                CustomCommands.AUDIO_DELAY_KEY,
                delayMillis,
            )
        },
    )
}

suspend fun MediaController.getAudioDelayMilliseconds(): Long = getAudioDelays().fileDelayMs

/** The file's delay, plus the Bluetooth output and its own delay when one is connected. */
data class AudioDelays(val fileDelayMs: Long, val deviceName: String?, val deviceDelayMs: Long)

suspend fun MediaController.getAudioDelays(): AudioDelays {
    val extras = sendCustomCommand(
        CustomCommands.GET_AUDIO_DELAY.sessionCommand,
        Bundle.EMPTY,
    ).await().extras
    return AudioDelays(
        fileDelayMs = extras.getLong(
            CustomCommands.AUDIO_DELAY_KEY,
            0L,
        ),
        deviceName = extras.getString(CustomCommands.AUDIO_DEVICE_NAME_KEY),
        deviceDelayMs = extras.getLong(
            CustomCommands.DEVICE_AUDIO_DELAY_KEY,
            0L,
        ),
    )
}

fun MediaController.setDeviceAudioDelayMilliseconds(delayMillis: Long) {
    sendCustomCommand(
        CustomCommands.SET_DEVICE_AUDIO_DELAY.sessionCommand,
        Bundle().apply {
            putLong(
                CustomCommands.DEVICE_AUDIO_DELAY_KEY,
                delayMillis,
            )
        },
    )
}

fun MediaController.setEngine(engine: PlaybackEngine) {
    sendCustomCommand(
        CustomCommands.SET_ENGINE.sessionCommand,
        Bundle().apply {
            putString(
                CustomCommands.ENGINE_KEY,
                engine.name,
            )
        },
    )
}

/** mpv can't see a surface resize, so the screen reports every new size. */
fun MediaController.setSurfaceSize(width: Int, height: Int) {
    sendCustomCommand(
        CustomCommands.SET_SURFACE_SIZE.sessionCommand,
        Bundle().apply {
            putInt(
                CustomCommands.SURFACE_WIDTH_KEY,
                width,
            )
            putInt(
                CustomCommands.SURFACE_HEIGHT_KEY,
                height,
            )
        },
    )
}

/** Shows a second subtitle track (mpv only); a null group ID hides it. */
fun MediaController.setSecondarySubtitle(trackGroupId: String?) {
    sendCustomCommand(
        CustomCommands.SET_SECONDARY_SUBTITLE.sessionCommand,
        Bundle().apply {
            putString(
                CustomCommands.SECONDARY_SUBTITLE_KEY,
                trackGroupId,
            )
        },
    )
}

suspend fun MediaController.getSecondarySubtitle(): String? {
    val result = sendCustomCommand(
        CustomCommands.GET_SECONDARY_SUBTITLE.sessionCommand,
        Bundle.EMPTY,
    ).await()
    return result.extras.getString(CustomCommands.SECONDARY_SUBTITLE_KEY)
}

fun MediaController.setUpscaler(upscaler: Upscaler) {
    sendCustomCommand(
        CustomCommands.SET_UPSCALER.sessionCommand,
        Bundle().apply {
            putString(
                CustomCommands.UPSCALER_KEY,
                upscaler.name,
            )
        },
    )
}

fun MediaController.setVideoAdjustments(adjustments: VideoAdjustments) {
    sendCustomCommand(
        CustomCommands.SET_VIDEO_ADJUSTMENTS.sessionCommand,
        Bundle().apply {
            putIntArray(
                CustomCommands.VIDEO_ADJUSTMENTS_KEY,
                adjustments.toIntArray(),
            )
        },
    )
}

fun MediaController.frameStep(forward: Boolean) {
    sendCustomCommand(
        CustomCommands.FRAME_STEP.sessionCommand,
        Bundle().apply {
            putBoolean(
                CustomCommands.FRAME_STEP_FORWARD_KEY,
                forward,
            )
        },
    )
}

/** Moves playback into a small window over other apps; false without the overlay permission. */
suspend fun MediaController.showPopup(): Boolean = sendCustomCommand(
    CustomCommands.SHOW_POPUP.sessionCommand,
    Bundle.EMPTY,
).await().resultCode == SessionResult.RESULT_SUCCESS

fun MediaController.seekToSubtitleLine(forward: Boolean) {
    sendCustomCommand(
        CustomCommands.SEEK_SUBTITLE_LINE.sessionCommand,
        Bundle().apply {
            putBoolean(
                CustomCommands.SUBTITLE_LINE_FORWARD_KEY,
                forward,
            )
        },
    )
}

/** Places subtitles that mpv draws itself; see the subtitle offset and size preferences. */
fun MediaController.setSubtitleLayout(offsetY: Float, textSize: Int) {
    sendCustomCommand(
        CustomCommands.SET_SUBTITLE_LAYOUT.sessionCommand,
        Bundle().apply {
            putFloat(
                CustomCommands.SUBTITLE_OFFSET_Y_KEY,
                offsetY,
            )
            putInt(
                CustomCommands.SUBTITLE_TEXT_SIZE_KEY,
                textSize,
            )
        },
    )
}

internal fun VideoAdjustments.toIntArray(): IntArray = intArrayOf(
    brightness,
    contrast,
    saturation,
    gamma,
    hue,
)

internal fun IntArray.toVideoAdjustments(): VideoAdjustments? = takeIf { it.size == 5 }?.let {
    VideoAdjustments(
        brightness = it[0],
        contrast = it[1],
        saturation = it[2],
        gamma = it[3],
        hue = it[4],
    )
}

fun MediaController.setAudioEffects(effects: AudioEffects) {
    sendCustomCommand(
        CustomCommands.SET_AUDIO_EFFECTS.sessionCommand,
        Bundle().apply {
            putBoolean(
                CustomCommands.EQUALIZER_ENABLED_KEY,
                effects.equalizerEnabled,
            )
            putIntArray(
                CustomCommands.EQUALIZER_GAINS_KEY,
                effects.bandGains.toIntArray(),
            )
            putInt(
                CustomCommands.BASS_BOOST_KEY,
                effects.bassBoost,
            )
            putBoolean(
                CustomCommands.NIGHT_AUDIO_KEY,
                effects.nightAudio,
            )
        },
    )
}

internal fun Bundle.audioEffects(): AudioEffects = AudioEffects(
    equalizerEnabled = getBoolean(CustomCommands.EQUALIZER_ENABLED_KEY),
    bandGains = getIntArray(CustomCommands.EQUALIZER_GAINS_KEY)?.toList()
        ?.takeIf { it.size == AudioEffects.BAND_FREQUENCIES.size }
        ?: AudioEffects().bandGains,
    bassBoost = getInt(CustomCommands.BASS_BOOST_KEY),
    nightAudio = getBoolean(CustomCommands.NIGHT_AUDIO_KEY),
)

fun MediaController.stopPlayerSession() {
    sendCustomCommand(
        CustomCommands.STOP_PLAYER_SESSION.sessionCommand,
        Bundle.EMPTY,
    )
}

fun MediaController.setLoudnessGain(gain: Int) {
    val args = Bundle().apply {
        putInt(
            CustomCommands.LOUDNESS_GAIN_KEY,
            gain,
        )
    }
    sendCustomCommand(
        CustomCommands.SET_LOUDNESS_GAIN.sessionCommand,
        args,
    )
}

suspend fun MediaController.getLoudnessGain(): Int {
    val result = sendCustomCommand(
        CustomCommands.GET_LOUDNESS_GAIN.sessionCommand,
        Bundle.EMPTY,
    )
    return result.await().extras.getInt(
        CustomCommands.LOUDNESS_GAIN_KEY,
        0,
    )
}

suspend fun MediaController.getIsLoudnessGainSupported(): Boolean {
    val result = sendCustomCommand(
        CustomCommands.IS_LOUDNESS_GAIN_SUPPORTED.sessionCommand,
        Bundle.EMPTY,
    )
    return result.await().extras.getBoolean(
        CustomCommands.IS_LOUDNESS_GAIN_SUPPORTED_KEY,
        false,
    )
}

suspend fun MediaController.setVideoDecoderMode(mode: DecoderMode): Boolean {
    val args = Bundle().apply {
        putString(
            CustomCommands.VIDEO_DECODER_MODE_KEY,
            mode.name,
        )
    }
    val result = sendCustomCommand(
        CustomCommands.SET_VIDEO_DECODER_MODE.sessionCommand,
        args,
    ).await()
    return result.resultCode == SessionResult.RESULT_SUCCESS
}

suspend fun MediaController.setAudioDecoderMode(mode: DecoderMode): Boolean {
    val args = Bundle().apply {
        putString(
            CustomCommands.AUDIO_DECODER_MODE_KEY,
            mode.name,
        )
    }
    val result = sendCustomCommand(
        CustomCommands.SET_AUDIO_DECODER_MODE.sessionCommand,
        args,
    ).await()
    return result.resultCode == SessionResult.RESULT_SUCCESS
}

internal fun Bundle.decoderServiceState(): DecoderServiceState {
    val videoMode = decoderMode(CustomCommands.VIDEO_DECODER_MODE_KEY)
    val audioMode = decoderMode(CustomCommands.AUDIO_DECODER_MODE_KEY)
    val status = getString(CustomCommands.DECODER_RECOVERY_STATUS_KEY)
        ?.let { value -> DecoderRecoveryStatus.entries.find { it.name == value } }
        ?: DecoderRecoveryStatus.NONE
    val trackType = getString(CustomCommands.DECODER_RECOVERY_TRACK_TYPE_KEY)
        ?.let { value -> DecoderTrackType.entries.find { it.name == value } }
    return DecoderServiceState(
        videoMode = videoMode,
        audioMode = audioMode,
        engine = getString(CustomCommands.ENGINE_KEY)
            ?.let { value -> PlaybackEngine.entries.find { it.name == value } }
            ?: PlaybackEngine.MEDIA3,
        abLoopStartMs = getLong(
            CustomCommands.AB_LOOP_START_KEY,
            C.TIME_UNSET,
        ).takeIf { it != C.TIME_UNSET },
        abLoopEndMs = getLong(
            CustomCommands.AB_LOOP_END_KEY,
            C.TIME_UNSET,
        ).takeIf { it != C.TIME_UNSET },
        engineSwitchedAutomatically = getBoolean(CustomCommands.ENGINE_SWITCHED_AUTOMATICALLY_KEY),
        engineChoice = getString(CustomCommands.ENGINE_CHOICE_KEY)
            ?.let { value -> PlaybackEngine.entries.find { it.name == value } }
            ?: PlaybackEngine.AUTO,
        recoveryState = DecoderRecoveryState(
            status = status,
            trackType = trackType,
            unsupportedMode = decoderMode(CustomCommands.UNSUPPORTED_DECODER_MODE_KEY),
        ),
    )
}

suspend fun MediaController.tryDecoderFallback(): Boolean {
    val result = sendCustomCommand(
        CustomCommands.TRY_DECODER_FALLBACK.sessionCommand,
        Bundle.EMPTY,
    ).await()
    return result.resultCode == SessionResult.RESULT_SUCCESS
}

internal fun Bundle.decoderMode(key: String): DecoderMode? {
    val value = getString(key) ?: return null
    return if (value ==
        "SOFTWARE"
    ) {
        DecoderMode.HARDWARE
    } else {
        DecoderMode.entries.find { it.name == value }
    }
}
