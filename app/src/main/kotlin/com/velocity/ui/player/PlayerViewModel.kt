package com.velocity.ui.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velocity.core.domain.model.MediaResolution
import com.velocity.core.domain.model.Movie
import com.velocity.core.domain.model.PlaybackRequest
import com.velocity.core.domain.repository.CatalogRepository
import com.velocity.core.domain.repository.LibraryRepository
import com.velocity.core.domain.repository.MediaResolverRepository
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
class PlayerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val resolverRepository: MediaResolverRepository,
    catalogRepository: CatalogRepository,
    private val libraryRepository: LibraryRepository,
) : ViewModel() {
    private val subjectId: String = checkNotNull(savedStateHandle[VelocityRoutes.ARG_SUBJECT_ID])
    private val detailPath: String = checkNotNull(savedStateHandle[VelocityRoutes.ARG_DETAIL_PATH])
    private val season: Int = savedStateHandle[VelocityRoutes.ARG_SEASON] ?: 0
    private val episode: Int = savedStateHandle[VelocityRoutes.ARG_EPISODE] ?: 0
    private val resolution = MutableStateFlow<MediaResolution?>(null)
    private var nextEpisodePrefetched = false
    private var prefetchedNextEpisode: MediaResolution? = null
    private val loading = MutableStateFlow(false)
    private val error = MutableStateFlow<String?>(null)

    val state: StateFlow<PlayerUiState> = combine(
        catalogRepository.observeMovie(subjectId),
        libraryRepository.observeProgress(subjectId),
        resolution,
        loading,
        error,
    ) { movie, progress, media, isLoading, errorMessage ->
        PlayerUiState(
            movie = movie,
            resolution = media,
            resumePositionMilliseconds = progress
                ?.takeIf { it.season == season && it.episode == episode }
                ?.positionMilliseconds
                ?: 0L,
            loading = isLoading,
            errorMessage = errorMessage,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        PlayerUiState(),
    )

    init {
        resolve()
    }

    fun resolve() {
        if (loading.value) return
        viewModelScope.launch {
            loading.value = true
            error.value = null
            when (
                val result = resolverRepository.resolve(
                    PlaybackRequest(subjectId, detailPath, season, episode),
                )
            ) {
                is VelocityResult.Success -> resolution.value = result.value
                is VelocityResult.Failure -> error.value = result.error.toMessage()
            }
            loading.value = false
        }
    }

    fun saveProgress(positionMilliseconds: Long, durationMilliseconds: Long) {
        val movie = state.value.movie ?: return
        viewModelScope.launch {
            libraryRepository.savePlaybackProgress(
                movie = movie,
                season = season,
                episode = episode,
                positionMilliseconds = positionMilliseconds,
                durationMilliseconds = durationMilliseconds,
            )
        }
        if (
            season > 0 &&
            episode > 0 &&
            durationMilliseconds > 0L &&
            positionMilliseconds.toDouble() / durationMilliseconds >= NEXT_EPISODE_PREFETCH_THRESHOLD &&
            !nextEpisodePrefetched
        ) {
            nextEpisodePrefetched = true
            viewModelScope.launch {
                val result = resolverRepository.resolve(
                    PlaybackRequest(subjectId, detailPath, season, episode + 1),
                )
                if (result is VelocityResult.Success) {
                    prefetchedNextEpisode = result.value
                }
            }
        }
    }

    private companion object {
        const val NEXT_EPISODE_PREFETCH_THRESHOLD = 0.80
    }
}

data class PlayerUiState(
    val movie: Movie? = null,
    val resolution: MediaResolution? = null,
    val resumePositionMilliseconds: Long = 0L,
    val loading: Boolean = false,
    val errorMessage: String? = null,
)

private fun VelocityError.toMessage(): String = when (this) {
    VelocityError.Offline -> "Connect to the internet to resolve this stream."
    VelocityError.Unauthorized -> "The playback service rejected the API credential."
    VelocityError.NoPlayableSource -> "No direct MP4 source is currently available."
    VelocityError.RateLimited -> "Playback is busy. Try again shortly."
    else -> "Playback could not be prepared."
}
