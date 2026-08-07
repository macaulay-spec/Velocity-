package com.velocity.core.network

import com.velocity.core.network.model.HotMoviesSeriesResponse
import com.velocity.core.network.model.ItemDetailsResponse
import com.velocity.core.network.model.MediaResolution
import com.velocity.core.network.model.MetadataMoviesResponse
import com.velocity.core.network.model.MovieSearchResponse
import com.velocity.core.network.model.TrendingResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface ApiService {
    /**
     * Leave [subjectType] null for playback discovery. Numeric subjectType values switch the
     * upstream route to TMDB-shaped records that do not contain detailPath.
     */
    @GET("api/search")
    suspend fun search(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("perPage") perPage: Int = 24,
        @Query("subjectType") subjectType: String? = null,
    ): MovieSearchResponse

    @GET("api/trending")
    suspend fun trending(
        @Query("page") page: Int = 0,
        @Query("perPage") perPage: Int = 18,
    ): TrendingResponse

    @GET("api/hot-movies-series")
    suspend fun hotMoviesAndSeries(): HotMoviesSeriesResponse

    @GET("api/item-details")
    suspend fun itemDetails(
        @Query("subjectId") subjectId: String,
        @Query("detailPath") detailPath: String? = null,
    ): ItemDetailsResponse

    @GET("api/media")
    suspend fun resolveMedia(
        @Query("subjectId") subjectId: String,
        @Query("detailPath") detailPath: String,
        @Query("season") season: Int = 0,
        @Query("episode") episode: Int = 0,
    ): MediaResolution

    /** Secondary metadata only. Its numeric TMDB IDs cannot be sent to /api/media. */
    @GET("api/v1/moviebox/movies")
    suspend fun metadataMovies(
        @Query("query") query: String? = null,
        @Query("page") page: Int = 1,
    ): MetadataMoviesResponse
}
