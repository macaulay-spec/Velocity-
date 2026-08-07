package com.velocity.core.data.repository

import androidx.paging.ExperimentalPagingApi
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import androidx.room.withTransaction
import com.velocity.core.data.di.IoDispatcher
import com.velocity.core.data.local.VelocityDatabase
import com.velocity.core.data.local.dao.DetailsDao
import com.velocity.core.data.local.dao.MovieDao
import com.velocity.core.data.local.dao.SearchDao
import com.velocity.core.data.local.entity.CastMemberEntity
import com.velocity.core.data.local.entity.ContentDetailsEntity
import com.velocity.core.data.local.entity.SeasonEntity
import com.velocity.core.data.mapper.toDomain
import com.velocity.core.data.mapper.toDomainOrNull
import com.velocity.core.data.mapper.toEntity
import com.velocity.core.data.mapper.toSnapshotOrNull
import com.velocity.core.data.paging.SearchRemoteMediator
import com.velocity.core.data.paging.buildSearchQueryKey
import com.velocity.core.domain.model.ContentDetails
import com.velocity.core.domain.model.HomeCatalog
import com.velocity.core.domain.model.Movie
import com.velocity.core.domain.model.SubjectType
import com.velocity.core.domain.repository.CatalogRepository
import com.velocity.core.domain.result.VelocityError
import com.velocity.core.domain.result.VelocityResult
import com.velocity.core.network.ApiService
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

@Singleton
class CatalogRepositoryImpl @Inject constructor(
    private val api: ApiService,
    private val database: VelocityDatabase,
    private val movieDao: MovieDao,
    private val searchDao: SearchDao,
    private val detailsDao: DetailsDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val clock: EpochClock,
) : CatalogRepository {
    override fun observeHome(): Flow<HomeCatalog> = combine(
        movieDao.observeFeed(FEED_TRENDING),
        movieDao.observeFeed(FEED_HOT_MOVIES),
        movieDao.observeFeed(FEED_HOT_SERIES),
    ) { trending, movies, series ->
        HomeCatalog(
            trending = trending.map { it.toDomain() },
            hotMovies = movies.map { it.toDomain() },
            hotSeries = series.map { it.toDomain() },
        )
    }.distinctUntilChanged()

    override fun observeMovie(subjectId: String): Flow<Movie?> =
        movieDao.observeMovie(subjectId).map { it?.toDomain() }.distinctUntilChanged()

    override fun observeDetails(subjectId: String): Flow<ContentDetails?> = combine(
        movieDao.observeMovie(subjectId),
        detailsDao.observeDetails(subjectId),
        detailsDao.observeCast(subjectId),
        detailsDao.observeSeasons(subjectId),
    ) { movie, details, cast, seasons ->
        if (movie == null || details == null) {
            null
        } else {
            ContentDetails(
                movie = movie.toDomain(),
                cast = cast.map(CastMemberEntity::toDomain),
                seasons = seasons.map(SeasonEntity::toDomain),
                updatedAtEpochMilliseconds = details.updatedAtEpochMilliseconds,
            )
        }
    }.distinctUntilChanged()

    @OptIn(ExperimentalPagingApi::class)
    override fun search(query: String, type: SubjectType?): Flow<PagingData<Movie>> {
        val normalized = query.trim()
        if (normalized.length < MIN_QUERY_LENGTH) return flowOf(PagingData.empty())
        val queryKey = buildSearchQueryKey(normalized, type)

        return Pager(
            config = PagingConfig(
                pageSize = SEARCH_PAGE_SIZE,
                prefetchDistance = SEARCH_PREFETCH_DISTANCE,
                enablePlaceholders = false,
                initialLoadSize = SEARCH_PAGE_SIZE,
            ),
            remoteMediator = SearchRemoteMediator(
                query = normalized,
                type = type,
                api = api,
                database = database,
                movieDao = movieDao,
                searchDao = searchDao,
                clock = clock,
            ),
            pagingSourceFactory = { searchDao.pagingSource(queryKey) },
        ).flow.map { pagingData -> pagingData.map { it.toDomain() } }
    }

    override suspend fun refreshHome(): VelocityResult<Unit> = remoteCall {
        val (trendingResponse, hotResponse) = coroutineScope {
            val trending = async { api.trending(page = 0, perPage = HOME_PAGE_SIZE) }
            val hot = async { api.hotMoviesAndSeries() }
            trending.await() to hot.await()
        }

        if (!trendingResponse.status) {
            return@remoteCall VelocityResult.Failure(
                apiError(trendingResponse.statusCode, trendingResponse.error ?: trendingResponse.message),
            )
        }
        if (!hotResponse.status) {
            return@remoteCall VelocityResult.Failure(
                apiError(hotResponse.statusCode, hotResponse.error ?: hotResponse.message),
            )
        }

        val now = clock.nowEpochMilliseconds()
        val trending = trendingResponse.data?.subjectList.orEmpty().toPlayableEntities(now)
        val hotMovies = hotResponse.data?.movie.orEmpty().toPlayableEntities(now)
        val hotSeries = hotResponse.data?.tv.orEmpty().toPlayableEntities(now)

        database.withTransaction {
            movieDao.replaceFeed(FEED_TRENDING, trending)
            movieDao.replaceFeed(FEED_HOT_MOVIES, hotMovies)
            movieDao.replaceFeed(FEED_HOT_SERIES, hotSeries)
        }
        VelocityResult.Success(Unit)
    }

    override suspend fun refreshDetails(
        subjectId: String,
        detailPath: String,
    ): VelocityResult<ContentDetails> {
        if (subjectId.isBlank() || detailPath.isBlank()) {
            return VelocityResult.Failure(
                VelocityError.InvalidRequest("subjectId and detailPath are required."),
            )
        }

        return remoteCall {
            val response = api.itemDetails(subjectId = subjectId, detailPath = detailPath)
            if (!response.status) {
                return@remoteCall VelocityResult.Failure(
                    apiError(response.statusCode, response.error ?: response.message),
                )
            }

            val snapshot = response.toSnapshotOrNull(
                fallbackSubjectId = subjectId,
                fallbackDetailPath = detailPath,
                nowEpochMilliseconds = clock.nowEpochMilliseconds(),
            ) ?: return@remoteCall VelocityResult.Failure(
                VelocityError.Upstream(response.statusCode, "Item details were incomplete."),
            )

            database.withTransaction {
                movieDao.upsertMovie(snapshot.movie)
                detailsDao.replaceDetails(snapshot.details, snapshot.cast, snapshot.seasons)
            }
            VelocityResult.Success(snapshot.toDomain())
        }
    }

    override suspend fun remember(movie: Movie) = withContext(ioDispatcher) {
        movieDao.upsertMovie(movie.toEntity(clock.nowEpochMilliseconds()))
    }

    private suspend fun <T> remoteCall(
        block: suspend () -> VelocityResult<T>,
    ): VelocityResult<T> = withContext(ioDispatcher) {
        try {
            block()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: IOException) {
            VelocityResult.Failure(VelocityError.Offline)
        } catch (http: HttpException) {
            VelocityResult.Failure(apiError(http.code(), http.message()))
        } catch (_: SerializationException) {
            VelocityResult.Failure(
                VelocityError.Upstream(null, "The API response did not match the expected contract."),
            )
        } catch (unexpected: Exception) {
            VelocityResult.Failure(VelocityError.Unexpected(unexpected))
        }
    }

    private companion object {
        const val FEED_TRENDING = "trending"
        const val FEED_HOT_MOVIES = "hot_movies"
        const val FEED_HOT_SERIES = "hot_series"
        const val MIN_QUERY_LENGTH = 2
        const val HOME_PAGE_SIZE = 18
        const val SEARCH_PAGE_SIZE = 24
        const val SEARCH_PREFETCH_DISTANCE = 8
    }
}

private fun List<com.velocity.core.network.model.SubjectDto>.toPlayableEntities(
    now: Long,
) = mapNotNull { it.toDomainOrNull() }
    .filter { it.hasResource && it.type in setOf(SubjectType.MOVIE, SubjectType.SERIES) }
    .distinctBy(Movie::subjectId)
    .map { it.toEntity(now) }

private fun apiError(statusCode: Int, message: String?): VelocityError = when (statusCode) {
    401, 403 -> VelocityError.Unauthorized
    429 -> VelocityError.RateLimited
    else -> VelocityError.Upstream(statusCode.takeIf { it > 0 }, message)
}
