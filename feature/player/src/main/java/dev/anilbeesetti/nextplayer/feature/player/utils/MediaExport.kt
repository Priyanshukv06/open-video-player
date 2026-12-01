package dev.anilbeesetti.nextplayer.feature.player.utils

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** What [exportClip] saves: the part as a video, or only its sound as an M4A file. */
enum class ClipKind(val extension: String, val mimeType: String) {
    VIDEO(
        extension = "mp4",
        mimeType = MimeTypes.VIDEO_MP4,
    ),
    AUDIO(
        extension = "m4a",
        mimeType = MimeTypes.AUDIO_MP4,
    ),
}

/**
 * Saves [startMs] to [endMs] of [uri] with Media3 Transformer, as an MP4 in
 * Movies/Open Video Player or as an M4A in Music/Open Video Player, and returns that folder, or
 * null when it fails. [onProgress] gets 0 to 100. Cancelling the coroutine stops the export.
 */
@UnstableApi
internal suspend fun Context.exportClip(
    uri: Uri,
    startMs: Long,
    endMs: Long,
    kind: ClipKind,
    name: String,
    onProgress: (Int) -> Unit,
): String? {
    val output = File(
        cacheDir,
        "clip-${System.currentTimeMillis()}.${kind.extension}",
    )
    try {
        val item = MediaItem.Builder()
            .setUri(uri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs)
                    .setEndPositionMs(endMs)
                    .build(),
            )
            .build()
        val edited = EditedMediaItem.Builder(item)
            .setRemoveVideo(kind == ClipKind.AUDIO)
            .build()
        if (!transform(
                edited,
                output,
                onProgress,
            )
        ) {
            return null
        }
        return saveToMediaStore(
            file = output,
            fileName = "${name.toSafeFileName()}.${kind.extension}",
            kind = kind,
        )
    } finally {
        output.delete()
    }
}

/** A clip name such as `Movie 00-01-02 to 00-02-03`, from the title and the clip's ends. */
internal fun clipName(title: String?, startMs: Long, endMs: Long): String {
    val base = title?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "Clip"
    return "$base ${startMs.clipTime()} to ${endMs.clipTime()}"
}

private fun Long.clipTime(): String {
    val ms = coerceAtLeast(0L)
    return String.format(
        Locale.ROOT,
        "%02d-%02d-%02d",
        ms / 3_600_000,
        ms / 60_000 % 60,
        ms / 1_000 % 60,
    )
}

// Transformer reports to the thread that starts it, so it runs on the main thread; the work
// itself happens on Transformer's own threads.
@UnstableApi
private suspend fun Context.transform(
    item: EditedMediaItem,
    output: File,
    onProgress: (Int) -> Unit,
): Boolean = withContext(Dispatchers.Main) {
    suspendCancellableCoroutine { continuation ->
        val handler = Handler(Looper.getMainLooper())
        val progress = ProgressHolder()
        lateinit var transformer: Transformer
        val poll = object : Runnable {
            override fun run() {
                if (transformer.getProgress(progress) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(progress.progress)
                }
                handler.postDelayed(
                    this,
                    PROGRESS_INTERVAL_MS,
                )
            }
        }
        transformer = Transformer.Builder(this@transform)
            // M4A holds AAC; video clips get AAC sound too where the source's can't go in MP4.
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(
                object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        handler.removeCallbacks(poll)
                        if (continuation.isActive) continuation.resume(true)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        handler.removeCallbacks(poll)
                        Log.w(
                            TAG,
                            "Export failed",
                            exportException,
                        )
                        if (continuation.isActive) continuation.resume(false)
                    }
                },
            )
            .build()
        transformer.start(
            item,
            output.path,
        )
        handler.post(poll)
        continuation.invokeOnCancellation {
            handler.post {
                handler.removeCallbacks(poll)
                transformer.cancel()
            }
        }
    }
}

private suspend fun Context.saveToMediaStore(
    file: File,
    fileName: String,
    kind: ClipKind,
): String? = withContext(Dispatchers.IO) {
    val directory = when (kind) {
        ClipKind.VIDEO -> Environment.DIRECTORY_MOVIES
        ClipKind.AUDIO -> Environment.DIRECTORY_MUSIC
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val collection = when (kind) {
            ClipKind.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            ClipKind.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val folder = "$directory/$APP_MEDIA_FOLDER"
        val values = ContentValues().apply {
            put(
                MediaStore.MediaColumns.DISPLAY_NAME,
                fileName,
            )
            put(
                MediaStore.MediaColumns.MIME_TYPE,
                kind.mimeType,
            )
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                folder,
            )
            put(
                MediaStore.MediaColumns.IS_PENDING,
                1,
            )
        }
        val uri = contentResolver.insert(
            collection,
            values,
        ) ?: return@withContext null
        runCatching {
            checkNotNull(contentResolver.openOutputStream(uri)).use { output ->
                file.inputStream().use { it.copyTo(output) }
            }
            contentResolver.update(
                uri,
                ContentValues().apply {
                    put(
                        MediaStore.MediaColumns.IS_PENDING,
                        0,
                    )
                },
                null,
                null,
            )
            folder
        }.getOrElse {
            contentResolver.delete(
                uri,
                null,
                null,
            )
            null
        }
    } else {
        // Before Android 10 the app's own folder needs no storage permission.
        val dir = getExternalFilesDir(directory) ?: return@withContext null
        runCatching {
            val saved = file.copyTo(
                File(
                    dir,
                    fileName,
                ),
                overwrite = true,
            )
            MediaScannerConnection.scanFile(
                this@saveToMediaStore,
                arrayOf(saved.path),
                arrayOf(kind.mimeType),
                null,
            )
            dir.path
        }.getOrNull()
    }
}

private const val PROGRESS_INTERVAL_MS = 500L
private const val TAG = "MediaExport"
