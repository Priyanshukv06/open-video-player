package dev.anilbeesetti.nextplayer.core.data.repository.fake

import android.net.Uri
import dev.anilbeesetti.nextplayer.core.data.models.VideoState
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.model.Bookmark
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaInfo
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import dev.anilbeesetti.nextplayer.core.model.Video
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeMediaRepository : MediaRepository {

    val videos = mutableListOf<Video>()
    val directories = mutableListOf<Folder>()
    private val updates = MutableStateFlow(value = 0L)

    override fun observeFolders(folderPath: String?): Flow<List<Folder>> = updates.map {
        directories.filter { folderPath == null || it.path.startsWith(prefix = folderPath) }
    }

    override fun observeVideos(folderPath: String?): Flow<List<Video>> = updates.map {
        videos.filter { folderPath == null || it.path.startsWith(prefix = folderPath) }
    }

    override suspend fun fetchFolders(folderPath: String?): List<Folder> = directories.filter {
        folderPath == null || it.path.startsWith(prefix = folderPath)
    }

    override suspend fun fetchVideos(folderPath: String?): List<Video> = videos.filter {
        folderPath == null || it.path.startsWith(prefix = folderPath)
    }

    override fun observePlaybackHistory(): Flow<List<Video>> = updates.map {
        videos.filter { it.lastPlayedAt != null }.sortedByDescending { it.lastPlayedAt?.time }
    }

    override fun observeTrashVideos(): Flow<List<Video>> = updates.map { emptyList() }

    override suspend fun getVideoByUri(uri: String): Video? = videos.find { it.uriString == uri }

    fun notifyMediaChanged() {
        updates.value += 1
    }

    override suspend fun getVideoState(uri: String): VideoState? = null

    override suspend fun getMediaInfo(uri: String): MediaInfo? = null

    override suspend fun clearPlaybackHistory() {
    }

    override suspend fun updateMediumLastPlayedTime(
        uri: String,
        lastPlayedTime: Long,
        duration: Long?,
    ) {
    }

    override suspend fun updateMediumPosition(uri: String, position: Long) {
    }

    override suspend fun updateMediumAudioTrack(uri: String, audioTrackIndex: Int) {
    }

    override suspend fun updateMediumSubtitleTrack(uri: String, subtitleTrackIndex: Int) {
    }

    override suspend fun updateMediumZoom(uri: String, zoom: Float) {
    }

    override suspend fun addExternalAudioToMedium(uri: String, audioUri: Uri) {
    }

    override suspend fun addExternalSubtitleToMedium(uri: String, subtitleUri: Uri) {
    }

    override suspend fun updateSubtitleDelay(uri: String, delay: Long) {
    }

    override suspend fun updateSubtitleSpeed(uri: String, speed: Float) {
    }

    override suspend fun updateAudioDelay(uri: String, delay: Long) {
    }

    override suspend fun updateAbLoop(uri: String, startMs: Long?, endMs: Long?) {
    }

    override suspend fun updateEngine(uri: String, engine: PlaybackEngine?) {
    }

    override suspend fun updateVideoDecoderMode(uri: String, mode: String?) {
    }

    override suspend fun updateAudioDecoderMode(uri: String, mode: String?) {
    }

    private val savedBookmarks = MutableStateFlow(emptyList<Bookmark>())

    override fun bookmarks(uri: String): Flow<List<Bookmark>> =
        savedBookmarks.map { all -> all.filter { it.uri == uri }.sortedBy { it.positionMs } }

    override suspend fun addBookmark(uri: String, positionMs: Long, label: String?) {
        savedBookmarks.update {
            it + Bookmark(
                id = (it.maxOfOrNull { bookmark -> bookmark.id } ?: 0) + 1,
                uri = uri,
                positionMs = positionMs,
                label = label,
                createdAt = 0,
            )
        }
    }

    override suspend fun deleteBookmark(id: Long) {
        savedBookmarks.update { bookmarks -> bookmarks.filterNot { it.id == id } }
    }
}
