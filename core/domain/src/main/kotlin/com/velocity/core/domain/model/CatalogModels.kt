package com.velocity.core.domain.model

data class HomeCatalog(
    val trending: List<Movie> = emptyList(),
    val hotMovies: List<Movie> = emptyList(),
    val hotSeries: List<Movie> = emptyList(),
) {
    val isEmpty: Boolean
        get() = trending.isEmpty() && hotMovies.isEmpty() && hotSeries.isEmpty()
}

data class ContentDetails(
    val movie: Movie,
    val cast: List<CastMember>,
    val seasons: List<Season>,
    val updatedAtEpochMilliseconds: Long,
)

data class CastMember(
    val staffId: String,
    val name: String,
    val character: String?,
    val avatarUrl: String?,
)

data class Season(
    val number: Int,
    val episodeCount: Int,
    val availableResolutions: List<Int>,
)

data class ContinueWatchingItem(
    val movie: Movie,
    val season: Int,
    val episode: Int,
    val positionMilliseconds: Long,
    val durationMilliseconds: Long,
    val updatedAtEpochMilliseconds: Long,
) {
    val progress: Float
        get() = if (durationMilliseconds <= 0L) 0f else
            (positionMilliseconds.toFloat() / durationMilliseconds).coerceIn(0f, 1f)
}

data class DownloadRecord(
    val subjectId: String,
    val title: String,
    val posterUrl: String?,
    val status: DownloadStatus,
    val progress: Float,
    val localPath: String?,
    val updatedAtEpochMilliseconds: Long,
)

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
}
