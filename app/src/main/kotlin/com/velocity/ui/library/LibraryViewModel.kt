package com.velocity.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velocity.core.domain.model.ContinueWatchingItem
import com.velocity.core.domain.model.DownloadRecord
import com.velocity.core.domain.model.Movie
import com.velocity.core.domain.repository.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: LibraryRepository,
) : ViewModel() {
    val state: StateFlow<LibraryUiState> = combine(
        repository.observeWatchlist(),
        repository.observeContinueWatching(),
        repository.observeDownloads(),
    ) { watchlist, continueWatching, downloads ->
        LibraryUiState(watchlist, continueWatching, downloads)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        LibraryUiState(),
    )

    fun removeFromWatchlist(movie: Movie) {
        viewModelScope.launch { repository.toggleWatchlist(movie) }
    }
}

data class LibraryUiState(
    val watchlist: List<Movie> = emptyList(),
    val continueWatching: List<ContinueWatchingItem> = emptyList(),
    val downloads: List<DownloadRecord> = emptyList(),
)
