package com.velocity.core.domain.repository

import com.velocity.core.domain.model.MediaResolution
import com.velocity.core.domain.model.Movie
import com.velocity.core.domain.model.Page
import com.velocity.core.domain.model.PlaybackRequest
import com.velocity.core.domain.model.SearchAndResolveRequest
import com.velocity.core.domain.model.SubjectType
import com.velocity.core.domain.result.VelocityResult

interface MediaResolverRepository {
    suspend fun search(
        query: String,
        page: Int = 1,
        perPage: Int = 24,
        type: SubjectType? = null,
    ): VelocityResult<Page<Movie>>

    suspend fun trending(
        page: Int = 0,
        perPage: Int = 18,
    ): VelocityResult<Page<Movie>>

    suspend fun resolve(request: PlaybackRequest): VelocityResult<MediaResolution>

    /**
     * Convenience orchestration for automation and deep links. It never plays an arbitrary first
     * result: selection must be by expected subject ID or by one unambiguous exact title match.
     */
    suspend fun searchAndResolve(
        request: SearchAndResolveRequest,
    ): VelocityResult<MediaResolution>
}
