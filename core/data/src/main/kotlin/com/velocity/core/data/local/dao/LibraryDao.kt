package com.velocity.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.velocity.core.data.local.entity.DownloadEntity
import com.velocity.core.data.local.entity.MovieEntity
import com.velocity.core.data.local.entity.PlaybackProgressEntity
import com.velocity.core.data.local.entity.ProgressWithMovie
import com.velocity.core.data.local.entity.WatchlistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {
    @Query(
        """
        SELECT movies.* FROM movies
        INNER JOIN watchlist ON movies.subjectId = watchlist.subjectId
        ORDER BY watchlist.addedAtEpochMilliseconds DESC
        """,
    )
    fun observeWatchlist(): Flow<List<MovieEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM watchlist WHERE subjectId = :subjectId)")
    fun observeIsWatchlisted(subjectId: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM watchlist WHERE subjectId = :subjectId)")
    suspend fun isWatchlisted(subjectId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addToWatchlist(entry: WatchlistEntity)

    @Query("DELETE FROM watchlist WHERE subjectId = :subjectId")
    suspend fun removeFromWatchlist(subjectId: String)

    @androidx.room.Transaction
    @Query(
        """
        SELECT playback_progress.* FROM playback_progress
        INNER JOIN movies ON movies.subjectId = playback_progress.subjectId
        WHERE playback_progress.positionMilliseconds > 0
          AND playback_progress.durationMilliseconds > 0
          AND playback_progress.positionMilliseconds < playback_progress.durationMilliseconds - 30000
        ORDER BY playback_progress.updatedAtEpochMilliseconds DESC
        """,
    )
    fun observeProgress(): Flow<List<ProgressWithMovie>>

    @androidx.room.Transaction
    @Query("SELECT * FROM playback_progress WHERE subjectId = :subjectId LIMIT 1")
    fun observeProgress(subjectId: String): Flow<ProgressWithMovie?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: PlaybackProgressEntity)

    @Query("DELETE FROM playback_progress WHERE subjectId = :subjectId")
    suspend fun deleteProgress(subjectId: String)

    @Query("SELECT * FROM downloads ORDER BY updatedAtEpochMilliseconds DESC")
    fun observeDownloads(): Flow<List<DownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(download: DownloadEntity)
}
