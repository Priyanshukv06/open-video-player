package dev.anilbeesetti.nextplayer.core.ui.extensions

import androidx.annotation.StringRes
import dev.anilbeesetti.nextplayer.core.model.ControlButton
import dev.anilbeesetti.nextplayer.core.ui.R

/** The button's name, as the settings list and screen readers say it. */
@get:StringRes
val ControlButton.labelRes: Int
    get() = when (this) {
        ControlButton.LOCK -> R.string.controls_lock
        ControlButton.CONTENT_SCALE -> R.string.video_zoom
        ControlButton.PICTURE_IN_PICTURE -> R.string.picture_in_picture
        ControlButton.BACKGROUND_PLAY -> R.string.background_play
        ControlButton.LOOP -> R.string.loop_mode
        ControlButton.SHUFFLE -> R.string.shuffle
        ControlButton.SCREENSHOT -> R.string.screenshot
        ControlButton.MUTE -> R.string.mute
        ControlButton.NIGHT_MODE -> R.string.night_mode
        ControlButton.SLEEP_TIMER -> R.string.sleep_timer
        ControlButton.AB_REPEAT -> R.string.ab_repeat
        ControlButton.FRAME_STEP -> R.string.frame_step
        ControlButton.BOOKMARKS -> R.string.bookmarks
        ControlButton.PICTURE -> R.string.picture
        ControlButton.POPUP -> R.string.popup_player
        ControlButton.TRIM -> R.string.trim
        ControlButton.CAST -> R.string.cast
    }
