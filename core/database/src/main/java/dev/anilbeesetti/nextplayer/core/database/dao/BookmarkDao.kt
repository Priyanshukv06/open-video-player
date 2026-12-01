package dev.anilbeesetti.nextplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import dev.anilbeesetti.nextplayer.core.database.entities.BookmarkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Insert
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM bookmark WHERE uri = :uri ORDER BY position_ms")
    fun observe(uri: String): Flow<List<BookmarkEntity>>
}
