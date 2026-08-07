package com.velocity.core.domain.model

data class Movie(
    val subjectId: String,
    val detailPath: String,
    val title: String,
    val type: SubjectType,
    val description: String?,
    val releaseDate: String?,
    val durationSeconds: Long?,
    val genres: List<String>,
    val posterUrl: String?,
    val backdropUrl: String?,
    val country: String?,
    val rating: Double?,
    val ratingCount: Long?,
    val availableSubtitleLanguages: List<String>,
    val hasResource: Boolean,
)

enum class SubjectType(val apiValue: Int?) {
    MOVIE(1),
    SERIES(2),
    SHORT_FORM(6),
    UNKNOWN(null),
    ;

    companion object {
        fun fromApiValue(value: Int?): SubjectType =
            entries.firstOrNull { it.apiValue == value } ?: UNKNOWN
    }
}

data class Page<T>(
    val items: List<T>,
    val page: Int,
    val perPage: Int,
    val hasMore: Boolean,
    val nextPage: Int?,
    val totalCount: Long?,
)
