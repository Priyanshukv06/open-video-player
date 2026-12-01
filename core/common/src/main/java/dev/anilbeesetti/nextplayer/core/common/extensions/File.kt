package dev.anilbeesetti.nextplayer.core.common.extensions

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun String.isValidFileName(): Boolean = isNotBlank() &&
    this != "." &&
    this != ".." &&
    none { it == '/' || it == '\\' || it == '\u0000' }

/** Sidecar subtitle formats; the last six play on the mpv engine. */
private val SUBTITLE_EXTENSIONS = listOf(
    "srt",
    "ssa",
    "ass",
    "vtt",
    "ttml",
    "smi",
    "sami",
    "sub",
    "idx",
    "sup",
    "mpl",
)

suspend fun File.getSubtitles(): List<File> = withContext(Dispatchers.IO) {
    val mediaName = this@getSubtitles.nameWithoutExtension
    val parentDir = this@getSubtitles.parentFile

    val found = SUBTITLE_EXTENSIONS.mapNotNull { extension ->
        val file = File(
            parentDir,
            "$mediaName.$extension",
        )
        file.takeIf { it.exists() && it.isFile }
    }
    // VobSub keeps its pictures in a .sub beside the .idx; only the .idx is a track.
    val hasVobSubIndex = found.any { it.extension == "idx" }
    found.filterNot { hasVobSubIndex && it.extension == "sub" }
}

suspend fun File.getLocalSubtitles(
    context: Context,
    excludeSubsList: List<Uri> = emptyList(),
): List<Uri> = withContext(Dispatchers.Default) {
    val excludeSubsPathSet = excludeSubsList.mapNotNull { context.getPath(uri = it) }.toSet()

    getSubtitles().mapNotNull { file ->
        if (file.path !in excludeSubsPathSet) {
            file.toUri()
        } else {
            null
        }
    }
}

fun String.getThumbnail(): File? {
    val filePathWithoutExtension = this.substringBeforeLast(delimiter = ".")
    val imageExtensions = listOf(
        "png",
        "jpg",
        "jpeg",
    )
    for (imageExtension in imageExtensions) {
        val file = File("$filePathWithoutExtension.$imageExtension")
        if (file.exists()) return file
    }
    return null
}

fun File.isSubtitle(): Boolean = extension.lowercase() in SUBTITLE_EXTENSIONS

fun File.deleteFiles() {
    try {
        listFiles()?.onEach { it.delete() }
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

val File.prettyName: String
    get() = name.takeIf { parent != "/storage/emulated" } ?: "Internal Storage"
