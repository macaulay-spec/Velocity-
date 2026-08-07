package com.velocity.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.velocity.core.data.local.entity.FeedEntryEntity
import com.velocity.core.data.local.entity.MovieEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MovieDao {
    @Query(
        """
        SELECT movies.* FROM movies
        INNER JOIN feed_entries ON movies.subjectId = feed_entries.subjectId
        WHERE feed_entries.feed = :feed
        ORDER BY feed_entries.position ASC
        """,
    )
    fun observeFeed(feed: String): Flow<List<MovieEntity>>

    @Query("SELECT * FROM movies WHERE subjectId = :subjectId LIMIT 1")
    fun observeMovie(subjectId: String): Flow<MovieEntity?>

    @Query("SELECT * FROM movies WHERE subjectId = :subjectId LIMIT 1")
    suspend fun movie(subjectId: String): MovieEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMovie(movie: MovieEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMovies(movies: List<MovieEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFeedEntries(entries: List<FeedEntryEntity>)

    @Query("DELETE FROM feed_entries WHERE feed = :feed")
    suspend fun deleteFeed(feed: String)

    @Transaction
    suspend fun replaceFeed(feed: String, movies: List<MovieEntity>) {
        upsertMovies(movies)
        deleteFeed(feed)
        insertFeedEntries(
            movies.mapIndexed { index, movie ->
                FeedEntryEntity(feed = feed, subjectId = movie.subjectId, position = index)
            },
        )
    }
}
