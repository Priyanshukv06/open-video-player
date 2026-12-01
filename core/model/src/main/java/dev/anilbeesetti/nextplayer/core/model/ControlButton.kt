package dev.anilbeesetti.nextplayer.core.model

/** Buttons the row under the player's seek bar can show, in the order the user picks. */
enum class ControlButton {
    LOCK,
    CONTENT_SCALE,
    PICTURE_IN_PICTURE,
    BACKGROUND_PLAY,
    LOOP,
    SHUFFLE,
    SCREENSHOT,
    MUTE,
    NIGHT_MODE,
    SLEEP_TIMER,
    AB_REPEAT,
    FRAME_STEP,
    BOOKMARKS,
    PICTURE,
    POPUP,
    TRIM,
    CAST,
    ;

    companion object {
        /** The row as the player has always shown it. */
        val DEFAULTS = listOf(
            LOCK,
            CONTENT_SCALE,
            PICTURE_IN_PICTURE,
            BACKGROUND_PLAY,
            LOOP,
            SHUFFLE,
        )
    }
}

/** Shows [button] at the end of the row, or takes it off the row. */
fun List<ControlButton>.toggled(button: ControlButton): List<ControlButton> =
    if (button in this) this - button else this + button

/** Moves [button] [steps] places along the row, negative towards the start. */
fun List<ControlButton>.moved(button: ControlButton, steps: Int): List<ControlButton> {
    val from = indexOf(button)
    if (from < 0) return this
    val to = (from + steps).coerceIn(indices)
    return toMutableList().apply {
        add(
            to,
            removeAt(from),
        )
    }
}
