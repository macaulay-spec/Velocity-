package com.velocity.ui.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velocity.core.domain.model.ContentDetails
import com.velocity.core.domain.repository.CatalogRepository
import com.velocity.core.domain.repository.LibraryRepository
import com.velocity.core.domain.result.VelocityError
import com.velocity.core.domain.result.VelocityResult
import com.velocity.navigation.VelocityRoutes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class DetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: CatalogRepository,
    private val libraryRepository: LibraryRepository,
) : ViewModel() {
    private val subjectId: String = checkNotNull(savedStateHandle[VelocityRoutes.ARG_SUBJECT_ID])
    private val detailPath: String = checkNotNull(savedStateHandle[VelocityRoutes.ARG_DETAIL_PATH])
    private val loading = MutableStateFlow(false)
    private val error = MutableStateFlow<String?>(null)

    val state: StateFlow<DetailsUiState> = combine(
        catalogRepository.observeDetails(subjectId),
        libraryRepository.observeIsWatchlisted(subjectId),
        loading,
        error,
    ) { details, isWatchlisted, isLoading, errorMessage ->
        DetailsUiState(details, isWatchlisted, isLoading, errorMessage)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        DetailsUiState(),
    )

    init {
        refresh()
    }

    fun refresh() {
        if (loading.value) return
        viewModelScope.launch {
            loading.value = true
            error.value = null
            when (val result = catalogRepository.refreshDetails(subjectId, detailPath)) {
                is VelocityResult.Success -> Unit
                is VelocityResult.Failure -> error.value = result.error.toMessage()
            }
            loading.value = false
        }
    }

    fun toggleWatchlist() {
        val movie = state.value.details?.movie ?: return
        viewModelScope.launch { libraryRepository.toggleWatchlist(movie) }
    }
}

data class DetailsUiState(
    val details: ContentDetails? = null,
    val isWatchlisted: Boolean = false,
    val loading: Boolean = false,
    val errorMessage: String? = null,
)

private fun VelocityError.toMessage(): String = when (this) {
    VelocityError.Offline -> "Offline. Saved details remain available."
    VelocityError.Unauthorized -> "The API credential was rejected."
    else -> "Details are temporarily unavailable."
}
