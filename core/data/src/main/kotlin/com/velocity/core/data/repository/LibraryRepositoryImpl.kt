package com.velocity.core.data.repository

import androidx.room.withTransaction
import com.velocity.core.data.di.IoDispatcher
import com.velocity.core.data.local.VelocityDatabase
import com.velocity.core.data.local.dao.LibraryDao
import com.velocity.core.data.local.dao.MovieDao
import com.velocity.core.data.local.entity.PlaybackProgressEntity
import com.velocity.core.data.local.entity.WatchlistEntity
import com.velocity.core.data.mapper.toDomain
import com.velocity.core.data.mapper.toEntity
import com.velocity.core.domain.model.ContinueWatchingItem
import com.velocity.core.domain.model.DownloadRecord
import com.velocity.core.domain.model.Movie
import com.velocity.core.domain.repository.LibraryRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class LibraryRepositoryImpl @Inject constructor(
    private val database: VelocityDatabase,
    private val movieDao: MovieDao,
    private val libraryDao: LibraryDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val clock: EpochClock,
) : LibraryRepository {
    override fun observeWatchlist(): Flow<List<Movie>> =
        libraryDao.observeWatchlist()
            .map { movies -> movies.map { it.toDomain() } }
            .distinctUntilChanged()

    override fun observeIsWatchlisted(subjectId: String): Flow<Boolean> =
        libraryDao.observeIsWatchlisted(subjectId).distinctUntilChanged()

    override fun observeContinueWatching(): Flow<List<ContinueWatchingItem>> =
        libraryDao.observeProgress()
            .map { rows ->
                rows.map { row ->
                    ContinueWatchingItem(
                        movie = row.movie.toDomain(),
                        season = row.progress.season,
                        episode = row.progress.episode,
                        positionMilliseconds = row.progress.positionMilliseconds,
                        durationMilliseconds = row.progress.durationMilliseconds,
                        updatedAtEpochMilliseconds = row.progress.updatedAtEpochMilliseconds,
                    )
                }
            }
            .distinctUntilChanged()

    override fun observeProgress(subjectId: String): Flow<ContinueWatchingItem?> =
        libraryDao.observeProgress(subjectId)
            .map { row ->
                row?.let {
                    ContinueWatchingItem(
                        movie = it.movie.toDomain(),
                        season = it.progress.season,
                        episode = it.progress.episode,
                        positionMilliseconds = it.progress.positionMilliseconds,
                        durationMilliseconds = it.progress.durationMilliseconds,
                        updatedAtEpochMilliseconds = it.progress.updatedAtEpochMilliseconds,
                    )
                }
            }
            .distinctUntilChanged()

    override fun observeDownloads(): Flow<List<DownloadRecord>> =
        libraryDao.observeDownloads()
            .map { downloads -> downloads.map { it.toDomain() } }
            .distinctUntilChanged()

    override suspend fun toggleWatchlist(movie: Movie) = withContext(ioDispatcher) {
        database.withTransaction {
            movieDao.upsertMovie(movie.toEntity(clock.nowEpochMilliseconds()))
            if (libraryDao.isWatchlisted(movie.subjectId)) {
                libraryDao.removeFromWatchlist(movie.subjectId)
            } else {
                libraryDao.addToWatchlist(
                    WatchlistEntity(
                        subjectId = movie.subjectId,
                        addedAtEpochMilliseconds = clock.nowEpochMilliseconds(),
                    ),
                )
            }
        }
    }

    override suspend fun savePlaybackProgress(
        movie: Movie,
        season: Int,
        episode: Int,
        positionMilliseconds: Long,
        durationMilliseconds: Long,
    ) = withContext(ioDispatcher) {
        if (durationMilliseconds <= 0L || positionMilliseconds < 0L) return@withContext

        database.withTransaction {
            movieDao.upsertMovie(movie.toEntity(clock.nowEpochMilliseconds()))
            if (positionMilliseconds >= durationMilliseconds - COMPLETION_WINDOW_MS) {
                libraryDao.deleteProgress(movie.subjectId)
            } else {
                libraryDao.upsertProgress(
                    PlaybackProgressEntity(
                        subjectId = movie.subjectId,
                        season = season.coerceAtLeast(0),
                        episode = episode.coerceAtLeast(0),
                        positionMilliseconds = positionMilliseconds,
                        durationMilliseconds = durationMilliseconds,
                        updatedAtEpochMilliseconds = clock.nowEpochMilliseconds(),
                    ),
                )
            }
        }
    }

    override suspend fun clearPlaybackProgress(subjectId: String) = withContext(ioDispatcher) {
        libraryDao.deleteProgress(subjectId)
    }

    private companion object {
        const val COMPLETION_WINDOW_MS = 30_000L
    }
}
