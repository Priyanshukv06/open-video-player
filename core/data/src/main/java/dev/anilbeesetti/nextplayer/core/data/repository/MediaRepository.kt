package dev.anilbeesetti.nextplayer.core.data.repository

import android.net.Uri
import dev.anilbeesetti.nextplayer.core.data.models.VideoState
import dev.anilbeesetti.nextplayer.core.model.Bookmark
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaInfo
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import dev.anilbeesetti.nextplayer.core.model.Video
import kotlinx.coroutines.flow.Flow

/**
 * Repository for accessing media (videos and folders) and managing video playback state.
 *
 * All methods that take a `folderPath` parameter will return media recursively
 * from that path and all its subdirectories.
 */
interface MediaRepository {

    /**
     * Observes all unique folders containing videos under the given path.
     *
     * @param folderPath The root path to search for videos, or null to scan all storage volumes.
     * @return A flow of folder lists.
     */
    fun observeFolders(folderPath: String? = null): Flow<List<Folder>>

    /**
     * Observes all videos under the given path recursively.
     *
     * @param folderPath The root path to search for videos, or null to scan all storage volumes.
     * @return A flow of video lists.
     */
    fun observeVideos(folderPath: String? = null): Flow<List<Video>>

    fun observePlaybackHistory(): Flow<List<Video>>
    fun observeTrashVideos(): Flow<List<Video>>

    /**
     * Fetches all unique folders containing videos under the given path (one-shot).
     *
     * @param folderPath The root path to search for videos, or null to scan all storage volumes.
     * @return List of folders.
     */
    suspend fun fetchFolders(folderPath: String? = null): List<Folder>

    /**
     * Fetches all videos under the given path recursively (one-shot).
     *
     * @param folderPath The root path to search for videos, or null to scan all storage volumes.
     * @return List of videos.
     */
    suspend fun fetchVideos(folderPath: String? = null): List<Video>

    suspend fun getVideoByUri(uri: String): Video?
    suspend fun getVideoState(uri: String): VideoState?
    suspend fun getMediaInfo(uri: String): MediaInfo?
    suspend fun clearPlaybackHistory()
    suspend fun updateMediumLastPlayedTime(
        uri: String,
        lastPlayedTime: Long,
        duration: Long? = null,
    )
    suspend fun updateMediumPosition(uri: String, position: Long)
    suspend fun updateMediumAudioTrack(uri: String, audioTrackIndex: Int)
    suspend fun updateMediumSubtitleTrack(uri: String, subtitleTrackIndex: Int)
    suspend fun updateMediumZoom(uri: String, zoom: Float)
    suspend fun addExternalAudioToMedium(uri: String, audioUri: Uri)
    suspend fun addExternalSubtitleToMedium(uri: String, subtitleUri: Uri)
    suspend fun updateSubtitleDelay(uri: String, delay: Long)
    suspend fun updateSubtitleSpeed(uri: String, speed: Float)
    suspend fun updateAudioDelay(uri: String, delay: Long)

    /** Saves the A-B repeat points for [uri]; null points clear the loop. */
    suspend fun updateAbLoop(uri: String, startMs: Long?, endMs: Long?)

    /** Saves the engine the user picked for [uri]; null lets the app choose again. */
    suspend fun updateEngine(uri: String, engine: PlaybackEngine?)
    suspend fun updateVideoDecoderMode(uri: String, mode: String?)
    suspend fun updateAudioDecoderMode(uri: String, mode: String?)

    /** Bookmarks of [uri], earliest first. */
    fun bookmarks(uri: String): Flow<List<Bookmark>>
    suspend fun addBookmark(uri: String, positionMs: Long, label: String? = null)
    suspend fun deleteBookmark(id: Long)
}
