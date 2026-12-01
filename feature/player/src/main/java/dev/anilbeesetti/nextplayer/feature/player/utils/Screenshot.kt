package dev.anilbeesetti.nextplayer.feature.player.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** The app's folder inside Pictures, Movies and Music. */
internal const val APP_MEDIA_FOLDER = "Open Video Player"

/**
 * Copies the frame on the video surface. It works for both engines because each draws into the
 * same SurfaceView; mpv's subtitles are part of its frame, the app's own subtitle layer is not.
 */
internal suspend fun SurfaceView.captureFrame(): Bitmap? = suspendCancellableCoroutine { result ->
    if (width <= 0 || height <= 0 || !holder.surface.isValid) {
        result.resume(null)
        return@suspendCancellableCoroutine
    }
    val bitmap = Bitmap.createBitmap(
        width,
        height,
        Bitmap.Config.ARGB_8888,
    )
    PixelCopy.request(
        this,
        bitmap,
        { status -> result.resume(bitmap.takeIf { status == PixelCopy.SUCCESS }) },
        Handler(Looper.getMainLooper()),
    )
}

/**
 * Saves [bitmap] as a PNG in Pictures/Open Video Player and returns that folder, or null. Before
 * Android 10 it goes to the app's own Pictures folder, which needs no storage permission.
 */
internal suspend fun Context.saveScreenshot(bitmap: Bitmap, name: String): String? =
    withContext(Dispatchers.IO) {
        val fileName = "${name.toSafeFileName()}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val folder = "${Environment.DIRECTORY_PICTURES}/$APP_MEDIA_FOLDER"
            val values = ContentValues().apply {
                put(
                    MediaStore.Images.Media.DISPLAY_NAME,
                    fileName,
                )
                put(
                    MediaStore.Images.Media.MIME_TYPE,
                    "image/png",
                )
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    folder,
                )
                put(
                    MediaStore.Images.Media.IS_PENDING,
                    1,
                )
            }
            val uri = contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values,
            ) ?: return@withContext null
            runCatching {
                checkNotNull(contentResolver.openOutputStream(uri)).use {
                    bitmap.compress(
                        Bitmap.CompressFormat.PNG,
                        100,
                        it,
                    )
                }
                contentResolver.update(
                    uri,
                    ContentValues().apply {
                        put(
                            MediaStore.Images.Media.IS_PENDING,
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
            val dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: return@withContext null
            runCatching {
                File(
                    dir,
                    fileName,
                ).outputStream().use {
                    bitmap.compress(
                        Bitmap.CompressFormat.PNG,
                        100,
                        it,
                    )
                }
                dir.path
            }.getOrNull()
        }
    }

/** A screenshot name such as `Movie 01-02-03.456`, from the video title and position. */
internal fun screenshotName(title: String?, positionMs: Long): String {
    val ms = positionMs.coerceAtLeast(0L)
    val time = String.format(
        Locale.ROOT,
        "%02d-%02d-%02d.%03d",
        ms / 3_600_000,
        ms / 60_000 % 60,
        ms / 1_000 % 60,
        ms % 1_000,
    )
    val base = title?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "Screenshot"
    return "$base $time"
}

internal fun String.toSafeFileName(): String = replace(
    Regex("[^\\p{L}\\p{N} ._-]"),
    "_",
).take(MAX_FILE_NAME_LENGTH)

private const val MAX_FILE_NAME_LENGTH = 120
