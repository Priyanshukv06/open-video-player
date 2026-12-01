package dev.anilbeesetti.nextplayer.core.model

/** A saved spot in a video. */
data class Bookmark(
    val id: Long,
    val uri: String,
    val positionMs: Long,
    val label: String?,
    val createdAt: Long,
)
