package dev.anilbeesetti.nextplayer.core.model

/** Text colours offered for subtitles, as ARGB. */
enum class SubtitleColor(val argb: Long) {
    WHITE(0xFFFFFFFF),
    YELLOW(0xFFFFEB3B),
    CYAN(0xFF4DD0E1),
    GREEN(0xFF9CCC65),
    ORANGE(0xFFFFB74D),
}

/** How subtitle text is separated from the video behind it. */
enum class SubtitleEdgeStyle {
    OUTLINE,
    DROP_SHADOW,
    NONE,
}
