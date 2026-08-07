package com.velocity.core.data.paging

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import androidx.room.withTransaction
import com.velocity.core.data.local.VelocityDatabase
import com.velocity.core.data.local.dao.MovieDao
import com.velocity.core.data.local.dao.SearchDao
import com.velocity.core.data.local.entity.MovieEntity
import com.velocity.core.data.local.entity.SearchPageEntity
import com.velocity.core.data.local.entity.SearchResultEntity
import com.velocity.core.data.mapper.toDomainOrNull
import com.velocity.core.data.mapper.toEntity
import com.velocity.core.data.repository.EpochClock
import com.velocity.core.domain.model.SubjectType
import com.velocity.core.network.ApiService
import java.util.Locale
import kotlinx.coroutines.CancellationException

@OptIn(ExperimentalPagingApi::class)
internal class SearchRemoteMediator(
    private val query: String,
    private val type: SubjectType?,
    private val api: ApiService,
    private val database: VelocityDatabase,
    private val movieDao: MovieDao,
    private val searchDao: SearchDao,
    private val clock: EpochClock,
) : RemoteMediator<Int, MovieEntity>() {
    private val queryKey = buildSearchQueryKey(query, type)

    override suspend fun initialize(): InitializeAction {
        val latest = searchDao.latestUpdate(queryKey) ?: return InitializeAction.LAUNCH_INITIAL_REFRESH
        val fresh = clock.nowEpochMilliseconds() - latest < CACHE_TTL_MILLISECONDS
        return if (fresh && searchDao.count(queryKey) > 0) {
            InitializeAction.SKIP_INITIAL_REFRESH
        } else {
            InitializeAction.LAUNCH_INITIAL_REFRESH
        }
    }

    override suspend fun load(
        loadType: LoadType,
        state: PagingState<Int, MovieEntity>,
    ): MediatorResult {
        val page = when (loadType) {
            LoadType.REFRESH -> FIRST_PAGE
            LoadType.PREPEND -> return MediatorResult.Success(endOfPaginationReached = true)
            LoadType.APPEND -> (searchDao.maxPage(queryKey) ?: 0) + 1
        }

        return try {
            val response = api.search(
                query = query,
                page = page,
                perPage = PAGE_SIZE,
                // This must remain null: numeric values return non-resolvable TMDB records.
                subjectType = null,
            )
            if (!response.status) {
                return MediatorResult.Error(
                    SearchApiException(response.statusCode, response.error ?: response.message),
                )
            }

            val now = clock.nowEpochMilliseconds()
            val movies = response.data?.items
                .orEmpty()
                .mapNotNull { it.toDomainOrNull() }
                .filter { movie ->
                    movie.hasResource &&
                        movie.type in setOf(SubjectType.MOVIE, SubjectType.SERIES) &&
                        (type == null || movie.type == type)
                }
                .distinctBy { it.subjectId }
                .map { it.toEntity(now) }

            val endOfPaginationReached = response.data?.pager?.hasMore != true
            database.withTransaction {
                if (loadType == LoadType.REFRESH) {
                    searchDao.clearResults(queryKey)
                    searchDao.clearPages(queryKey)
                }
                movieDao.upsertMovies(movies)
                searchDao.insert(
                    movies.mapIndexed { index, movie ->
                        SearchResultEntity(
                            queryKey = queryKey,
                            subjectId = movie.subjectId,
                            page = page,
                            position = ((page - 1) * PAGE_SIZE) + index,
                            updatedAtEpochMilliseconds = now,
                        )
                    },
                )
                searchDao.insertPage(
                    SearchPageEntity(
                        queryKey = queryKey,
                        page = page,
                        endOfPaginationReached = endOfPaginationReached,
                        updatedAtEpochMilliseconds = now,
                    ),
                )
            }

            MediatorResult.Success(endOfPaginationReached = endOfPaginationReached)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            MediatorResult.Error(error)
        }
    }

    private companion object {
        const val FIRST_PAGE = 1
        const val PAGE_SIZE = 24
        const val CACHE_TTL_MILLISECONDS = 15 * 60 * 1_000L
    }
}

private class SearchApiException(statusCode: Int, message: String?) :
    Exception("Search failed with API status $statusCode: ${message ?: "Unknown error"}")

internal fun buildSearchQueryKey(query: String, type: SubjectType?): String =
    query.trim().lowercase(Locale.ROOT) + "|" + (type?.name ?: "ALL")
