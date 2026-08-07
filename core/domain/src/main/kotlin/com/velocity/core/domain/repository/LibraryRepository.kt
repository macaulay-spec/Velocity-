package com.velocity.core.domain.repository

import com.velocity.core.domain.model.ContinueWatchingItem
import com.velocity.core.domain.model.DownloadRecord
import com.velocity.core.domain.model.Movie
import kotlinx.coroutines.flow.Flow

interface LibraryRepository {
    fun observeWatchlist(): Flow<List<Movie>>

    fun observeIsWatchlisted(subjectId: String): Flow<Boolean>

    fun observeContinueWatching(): Flow<List<ContinueWatchingItem>>

    fun observeProgress(subjectId: String): Flow<ContinueWatchingItem?>

    fun observeDownloads(): Flow<List<DownloadRecord>>

    suspend fun toggleWatchlist(movie: Movie)

    suspend fun savePlaybackProgress(
        movie: Movie,
        season: Int,
        episode: Int,
        positionMilliseconds: Long,
        durationMilliseconds: Long,
    )

    suspend fun clearPlaybackProgress(subjectId: String)
}
