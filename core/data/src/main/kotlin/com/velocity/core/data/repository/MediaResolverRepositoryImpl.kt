package com.velocity.core.data.repository

import com.velocity.core.data.di.IoDispatcher
import com.velocity.core.data.mapper.toDomainOrNull
import com.velocity.core.domain.model.MediaResolution as DomainMediaResolution
import com.velocity.core.domain.model.Movie
import com.velocity.core.domain.model.Page
import com.velocity.core.domain.model.PlaybackRequest
import com.velocity.core.domain.model.SearchAndResolveRequest
import com.velocity.core.domain.model.SubjectType
import com.velocity.core.domain.repository.MediaResolverRepository
import com.velocity.core.domain.result.VelocityError
import com.velocity.core.domain.result.VelocityResult
import com.velocity.core.network.ApiService
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import retrofit2.HttpException

@Singleton
class MediaResolverRepositoryImpl @Inject constructor(
    private val api: ApiService,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val clock: EpochClock = EpochClock.System,
) : MediaResolverRepository {
    override suspend fun search(
        query: String,
        page: Int,
        perPage: Int,
        type: SubjectType?,
    ): VelocityResult<Page<Movie>> {
        val normalizedQuery = query.trim()
        if (normalizedQuery.length !in MIN_QUERY_LENGTH..MAX_QUERY_LENGTH) {
            return VelocityResult.Failure(
                VelocityError.InvalidRequest(
                    "Search query must contain between $MIN_QUERY_LENGTH and $MAX_QUERY_LENGTH characters.",
                ),
            )
        }
        if (page < 1 || perPage !in 1..MAX_PAGE_SIZE) {
            return VelocityResult.Failure(
                VelocityError.InvalidRequest("Invalid page or perPage value."),
            )
        }

        return apiCall {
            val response = api.search(
                query = normalizedQuery,
                page = page,
                perPage = perPage,
                // Omitting subjectType is mandatory for resolver-compatible MovieBox results.
                // Numeric values switch this endpoint to TMDB records without detailPath.
                subjectType = null,
            )
            if (!response.status) {
                return@apiCall VelocityResult.Failure(
                    response.toApiError(),
                )
            }

            val pager = response.data?.pager
            val movies = response.data?.items
                .orEmpty()
                .mapNotNull { it.toDomainOrNull() }
                .filter { movie -> type == null || movie.type == type }
            VelocityResult.Success(
                Page(
                    items = movies,
                    page = pager?.page.asIntOrNull() ?: response.page,
                    perPage = pager?.perPage ?: response.perPage,
                    hasMore = pager?.hasMore ?: false,
                    nextPage = pager?.nextPage.asIntOrNull(),
                    // The upstream count covers all subject types when filtering locally.
                    totalCount = pager?.totalCount.takeIf { type == null },
                ),
            )
        }
    }

    override suspend fun trending(
        page: Int,
        perPage: Int,
    ): VelocityResult<Page<Movie>> {
        if (page < 0 || perPage !in 1..MAX_PAGE_SIZE) {
            return VelocityResult.Failure(
                VelocityError.InvalidRequest("Invalid page or perPage value."),
            )
        }

        return apiCall {
            val response = api.trending(page = page, perPage = perPage)
            if (!response.status) {
                return@apiCall VelocityResult.Failure(response.toApiError())
            }

            val pager = response.data?.pager
            VelocityResult.Success(
                Page(
                    items = response.data?.subjectList.orEmpty().mapNotNull { it.toDomainOrNull() },
                    page = pager?.page.asIntOrNull() ?: response.page,
                    perPage = pager?.perPage ?: response.perPage,
                    hasMore = pager?.hasMore ?: false,
                    nextPage = pager?.nextPage.asIntOrNull(),
                    totalCount = pager?.totalCount,
                ),
            )
        }
    }

    override suspend fun resolve(
        request: PlaybackRequest,
    ): VelocityResult<DomainMediaResolution> {
        request.validationError()?.let { error ->
            return VelocityResult.Failure(VelocityError.InvalidRequest(error))
        }

        return apiCall {
            val response = api.resolveMedia(
                subjectId = request.subjectId,
                detailPath = request.detailPath,
                season = request.season,
                episode = request.episode,
            )
            if (!response.status) {
                return@apiCall VelocityResult.Failure(response.toApiError())
            }

            val resolution = response.toDomainOrNull(clock.nowEpochMilliseconds())
                ?: return@apiCall VelocityResult.Failure(VelocityError.NoPlayableSource)

            VelocityResult.Success(resolution)
        }
    }

    override suspend fun searchAndResolve(
        request: SearchAndResolveRequest,
    ): VelocityResult<DomainMediaResolution> {
        val query = request.query.trim()
        if (query.length !in MIN_QUERY_LENGTH..MAX_QUERY_LENGTH) {
            return VelocityResult.Failure(
                VelocityError.InvalidRequest(
                    "Search query must contain between $MIN_QUERY_LENGTH and $MAX_QUERY_LENGTH characters.",
                ),
            )
        }
        if (request.expectedSubjectId?.isBlank() == true) {
            return VelocityResult.Failure(
                VelocityError.InvalidRequest("expectedSubjectId cannot be blank."),
            )
        }
        val expectedReleaseYear = request.expectedReleaseYear
        if (expectedReleaseYear != null && expectedReleaseYear !in 1888..2100) {
            return VelocityResult.Failure(
                VelocityError.InvalidRequest("expectedReleaseYear is outside the supported range."),
            )
        }
        if (request.season < 0 || request.episode < 0) {
            return VelocityResult.Failure(
                VelocityError.InvalidRequest("season and episode cannot be negative."),
            )
        }

        val collected = mutableListOf<Movie>()
        var page = 1
        var hasMore: Boolean

        do {
            when (val result = search(query = query, page = page, perPage = MAX_PAGE_SIZE)) {
                is VelocityResult.Failure -> return result
                is VelocityResult.Success -> {
                    collected += result.value.items
                    hasMore = result.value.hasMore
                    val proposedNextPage = result.value.nextPage ?: (page + 1)
                    page = proposedNextPage.takeIf { it > page } ?: (page + 1)
                }
            }
        } while (
            hasMore &&
            page <= MAX_SEARCH_AND_RESOLVE_PAGES &&
            request.expectedSubjectId?.let { expected -> collected.none { it.subjectId == expected } } != false
        )

        if (collected.isEmpty()) {
            return VelocityResult.Failure(VelocityError.NoSearchResults)
        }

        val selected = selectExactMatch(request, collected)
            ?: return noMatchFailure(request, collected)

        return resolve(
            PlaybackRequest(
                subjectId = selected.subjectId,
                detailPath = selected.detailPath,
                season = request.season,
                episode = request.episode,
            ),
        )
    }

    private suspend fun <T> apiCall(
        block: suspend () -> VelocityResult<T>,
    ): VelocityResult<T> = withContext(ioDispatcher) {
        try {
            block()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: IOException) {
            VelocityResult.Failure(VelocityError.Offline)
        } catch (http: HttpException) {
            VelocityResult.Failure(http.code().toHttpError(http.message()))
        } catch (serialization: SerializationException) {
            VelocityResult.Failure(
                VelocityError.Upstream(
                    statusCode = null,
                    message = "The API response did not match the expected contract.",
                ),
            )
        } catch (unexpected: Exception) {
            VelocityResult.Failure(VelocityError.Unexpected(unexpected))
        }
    }

    private fun selectExactMatch(
        request: SearchAndResolveRequest,
        movies: List<Movie>,
    ): Movie? {
        val playable = movies.filter { movie ->
            movie.hasResource && movie.type in setOf(SubjectType.MOVIE, SubjectType.SERIES)
        }

        request.expectedSubjectId?.let { expected ->
            return playable.singleOrNull { it.subjectId == expected }
        }

        val normalizedQuery = request.query.normalizedTitle()
        val exactMatches = playable.filter { movie ->
            movie.title.normalizedTitle() == normalizedQuery &&
                request.expectedReleaseYear?.let { year -> movie.releaseYear() == year } != false
        }

        return exactMatches.singleOrNull()
    }

    private fun noMatchFailure(
        request: SearchAndResolveRequest,
        movies: List<Movie>,
    ): VelocityResult.Failure {
        if (request.expectedSubjectId != null) {
            return VelocityResult.Failure(VelocityError.NoExactSearchMatch)
        }

        val normalizedQuery = request.query.normalizedTitle()
        val matches = movies.filter { movie ->
            movie.hasResource &&
                movie.type in setOf(SubjectType.MOVIE, SubjectType.SERIES) &&
                movie.title.normalizedTitle() == normalizedQuery &&
                request.expectedReleaseYear?.let { year -> movie.releaseYear() == year } != false
        }

        return if (matches.size > 1) {
            VelocityResult.Failure(
                VelocityError.AmbiguousSearchMatch(matches.map(Movie::subjectId)),
            )
        } else {
            VelocityResult.Failure(VelocityError.NoExactSearchMatch)
        }
    }

    private companion object {
        const val MIN_QUERY_LENGTH = 2
        const val MAX_QUERY_LENGTH = 200
        const val MAX_PAGE_SIZE = 24
        const val MAX_SEARCH_AND_RESOLVE_PAGES = 3
    }
}

interface EpochClock {
    fun nowEpochMilliseconds(): Long

    data object System : EpochClock {
        override fun nowEpochMilliseconds(): Long = java.lang.System.currentTimeMillis()
    }
}

private fun PlaybackRequest.validationError(): String? = when {
    subjectId.isBlank() -> "subjectId is required."
    detailPath.isBlank() -> "detailPath is required."
    season < 0 -> "season cannot be negative."
    episode < 0 -> "episode cannot be negative."
    else -> null
}

private fun com.velocity.core.network.model.MovieSearchResponse.toApiError(): VelocityError =
    statusCode.toHttpError(error ?: message)

private fun com.velocity.core.network.model.TrendingResponse.toApiError(): VelocityError =
    statusCode.toHttpError(error ?: message)

private fun com.velocity.core.network.model.MediaResolution.toApiError(): VelocityError =
    statusCode.toHttpError(error ?: message)

private fun Int.toHttpError(message: String?): VelocityError = when (this) {
    401, 403 -> VelocityError.Unauthorized
    429 -> VelocityError.RateLimited
    else -> VelocityError.Upstream(statusCode = takeIf { it > 0 }, message = message)
}

private fun kotlinx.serialization.json.JsonElement?.asIntOrNull(): Int? =
    (this as? JsonPrimitive)?.let { primitive ->
        primitive.intOrNull ?: primitive.content.toIntOrNull()
    }

private fun String.normalizedTitle(): String =
    lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

private fun Movie.releaseYear(): Int? = releaseDate?.take(4)?.toIntOrNull()
