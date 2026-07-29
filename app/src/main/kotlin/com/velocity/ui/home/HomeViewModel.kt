package com.velocity.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velocity.core.domain.model.ContinueWatchingItem
import com.velocity.core.domain.model.HomeCatalog
import com.velocity.core.domain.repository.CatalogRepository
import com.velocity.core.domain.repository.LibraryRepository
import com.velocity.core.domain.result.VelocityError
import com.velocity.core.domain.result.VelocityResult
import com.velocity.ui.common.PosterPrefetcher
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
    libraryRepository: LibraryRepository,
    private val posterPrefetcher: PosterPrefetcher,
) : ViewModel() {
    private val refreshing = MutableStateFlow(false)
    private val error = MutableStateFlow<String?>(null)

    val state: StateFlow<HomeUiState> = combine(
        catalogRepository.observeHome(),
        libraryRepository.observeContinueWatching(),
        refreshing,
        error,
    ) { catalog, continueWatching, isRefreshing, errorMessage ->
        HomeUiState(catalog, continueWatching, isRefreshing, errorMessage)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    init {
        refresh()
        viewModelScope.launch {
            catalogRepository.observeHome().collect { catalog ->
                posterPrefetcher.enqueue(
                    (catalog.trending + catalog.hotMovies + catalog.hotSeries).map { it.posterUrl },
                )
            }
        }
    }

    fun refresh() {
        if (refreshing.value) return
        viewModelScope.launch {
            refreshing.value = true
            error.value = null
            when (val result = catalogRepository.refreshHome()) {
                is VelocityResult.Success -> Unit
                is VelocityResult.Failure -> error.value = result.error.toMessage()
            }
            refreshing.value = false
        }
    }
}

data class HomeUiState(
    val catalog: HomeCatalog = HomeCatalog(),
    val continueWatching: List<ContinueWatchingItem> = emptyList(),
    val refreshing: Boolean = false,
    val errorMessage: String? = null,
)

private fun VelocityError.toMessage(): String = when (this) {
    VelocityError.Offline -> "You appear to be offline. Showing saved content."
    VelocityError.Unauthorized -> "The development API credential was rejected."
    VelocityError.RateLimited -> "The catalog is busy. Please try again shortly."
    else -> "The catalog could not be refreshed."
}
