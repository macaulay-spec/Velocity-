package com.velocity.core.data.repository

import com.velocity.core.domain.model.SearchAndResolveRequest
import com.velocity.core.domain.model.SubjectType
import com.velocity.core.domain.result.VelocityResult
import com.velocity.core.network.ApiService
import com.velocity.core.network.model.HotMoviesSeriesResponse
import com.velocity.core.network.model.ItemDetailsResponse
import com.velocity.core.network.model.MediaDownloadDto
import com.velocity.core.network.model.MediaPayloadDto
import com.velocity.core.network.model.MediaPayloadEnvelopeDto
import com.velocity.core.network.model.MediaResolution
import com.velocity.core.network.model.MediaResolutionDataDto
import com.velocity.core.network.model.MetadataMoviesResponse
import com.velocity.core.network.model.MovieSearchResponse
import com.velocity.core.network.model.SearchDataDto
import com.velocity.core.network.model.SubjectDto
import com.velocity.core.network.model.TrendingResponse
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaResolverRepositoryImplTest {
    @Test
    fun `movie filter stays local so search retains resolver identifiers`() = runTest {
        val api = FakeApiService(
            searchResponse = searchResponse(
                SubjectDto(
                    subjectId = "music",
                    detailPath = "music-path",
                    subjectType = 6,
                    title = "Music result",
                    hasResource = true,
                ),
                SubjectDto(
                    subjectId = "movie",
                    detailPath = "movie-path",
                    subjectType = 1,
                    title = "Target Movie",
                    hasResource = true,
                ),
            ),
        )
        val repository = MediaResolverRepositoryImpl(
            api = api,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            clock = FixedClock,
        )

        val result = repository.search("Target Movie", type = SubjectType.MOVIE)

        assertNull(api.capturedSubjectType)
        when (result) {
            is VelocityResult.Success ->
                assertEquals("movie", result.value.items.single().subjectId)
            is VelocityResult.Failure ->
                throw AssertionError("Expected search success but received ${result.error}")
        }
    }

    @Test
    fun `search and resolve chooses exact title instead of unrelated first result`() = runTest {
        val api = FakeApiService(
            searchResponse = searchResponse(
                SubjectDto(
                    subjectId = "wrong",
                    detailPath = "wrong-path",
                    subjectType = 1,
                    title = "Unrelated Result",
                    hasResource = true,
                ),
                SubjectDto(
                    subjectId = "correct",
                    detailPath = "correct-path",
                    subjectType = 1,
                    title = "Night Current",
                    hasResource = true,
                ),
            ),
        )
        val repository = MediaResolverRepositoryImpl(
            api = api,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            clock = FixedClock,
        )

        val result = repository.searchAndResolve(SearchAndResolveRequest(query = "Night Current"))

        assertTrue(result is VelocityResult.Success)
        assertEquals("correct", api.resolvedSubjectId)
        assertEquals("correct-path", api.resolvedDetailPath)
    }

    private fun searchResponse(vararg subjects: SubjectDto) = MovieSearchResponse(
        status = true,
        statusCode = 200,
        page = 1,
        perPage = 24,
        data = SearchDataDto(items = subjects.toList()),
    )

    private data object FixedClock : EpochClock {
        override fun nowEpochMilliseconds(): Long = 100L
    }
}

private class FakeApiService(
    private val searchResponse: MovieSearchResponse,
) : ApiService {
    var capturedSubjectType: String? = "not-called"
    var resolvedSubjectId: String? = null
    var resolvedDetailPath: String? = null

    override suspend fun search(
        query: String,
        page: Int,
        perPage: Int,
        subjectType: String?,
    ): MovieSearchResponse {
        capturedSubjectType = subjectType
        return searchResponse
    }

    override suspend fun trending(page: Int, perPage: Int): TrendingResponse = TrendingResponse()

    override suspend fun hotMoviesAndSeries(): HotMoviesSeriesResponse = HotMoviesSeriesResponse()

    override suspend fun itemDetails(subjectId: String, detailPath: String?): ItemDetailsResponse =
        ItemDetailsResponse()

    override suspend fun resolveMedia(
        subjectId: String,
        detailPath: String,
        season: Int,
        episode: Int,
    ): MediaResolution {
        resolvedSubjectId = subjectId
        resolvedDetailPath = detailPath
        return MediaResolution(
            status = true,
            statusCode = 200,
            subjectId = subjectId,
            detailPath = detailPath,
            season = season,
            episode = episode,
            data = MediaResolutionDataDto(
                downloads = MediaPayloadEnvelopeDto(
                    data = MediaPayloadDto(
                        downloads = listOf(
                            MediaDownloadDto(
                                id = "source",
                                url = "https://cdn.example/video.mp4?t=2000000000",
                                resolution = 1080,
                                size = JsonPrimitive("1000"),
                            ),
                        ),
                    ),
                ),
            ),
        )
    }

    override suspend fun metadataMovies(query: String?, page: Int): MetadataMoviesResponse =
        MetadataMoviesResponse()
}
