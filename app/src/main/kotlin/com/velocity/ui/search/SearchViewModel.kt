package com.velocity.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.velocity.core.domain.model.Movie
import com.velocity.core.domain.model.SubjectType
import com.velocity.core.domain.repository.CatalogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
) : ViewModel() {
    val query = MutableStateFlow("")
    val type = MutableStateFlow<SubjectType?>(null)

    val results: Flow<PagingData<Movie>> = combine(
        query.map(String::trim).debounce(350).distinctUntilChanged(),
        type,
    ) { searchQuery, subjectType -> searchQuery to subjectType }
        .flatMapLatest { (searchQuery, subjectType) ->
            if (searchQuery.length < 2) {
                flowOf(PagingData.empty())
            } else {
                catalogRepository.search(searchQuery, subjectType)
            }
        }
        .cachedIn(viewModelScope)

    fun updateQuery(value: String) {
        query.value = value.take(MAX_QUERY_LENGTH)
    }

    fun updateType(value: SubjectType?) {
        type.value = value
    }

    suspend fun remember(movie: Movie) {
        catalogRepository.remember(movie)
    }

    private companion object {
        const val MAX_QUERY_LENGTH = 200
    }
}
