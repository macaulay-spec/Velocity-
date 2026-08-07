package com.velocity.core.domain.repository

import androidx.paging.PagingData
import com.velocity.core.domain.model.ContentDetails
import com.velocity.core.domain.model.HomeCatalog
import com.velocity.core.domain.model.Movie
import com.velocity.core.domain.model.SubjectType
import com.velocity.core.domain.result.VelocityResult
import kotlinx.coroutines.flow.Flow

interface CatalogRepository {
    fun observeHome(): Flow<HomeCatalog>

    fun observeMovie(subjectId: String): Flow<Movie?>

    fun observeDetails(subjectId: String): Flow<ContentDetails?>

    fun search(query: String, type: SubjectType? = null): Flow<PagingData<Movie>>

    suspend fun refreshHome(): VelocityResult<Unit>

    suspend fun refreshDetails(
        subjectId: String,
        detailPath: String,
    ): VelocityResult<ContentDetails>

    suspend fun remember(movie: Movie)
}
