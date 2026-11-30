package dev.anilbeesetti.nextplayer.youtube

import android.net.Uri
import androidx.core.net.toUri

internal object YoutubeLinks {
    private val hosts = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtu.be",
        "www.youtube-nocookie.com",
    )
    private val link = Regex("""https?://[^\s"'<>]+""")

    fun isYoutube(uri: Uri): Boolean = uri.scheme?.lowercase() in setOf(
        "http",
        "https",
    ) &&
        uri.host?.lowercase() in hosts

    /** The first web link in shared text, such as "Watch this https://youtu.be/abc". */
    fun firstLink(text: String): Uri? = link.find(text)?.value?.trimEnd(
        '.',
        ',',
        ')',
        ']',
    )?.toUri()
}
