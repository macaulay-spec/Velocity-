package com.velocity.core.data.mapper

import com.velocity.core.data.local.entity.CastMemberEntity
import com.velocity.core.data.local.entity.ContentDetailsEntity
import com.velocity.core.data.local.entity.MovieEntity
import com.velocity.core.data.local.entity.SeasonEntity
import com.velocity.core.domain.model.ContentDetails
import com.velocity.core.network.model.ItemDetailsResponse

internal data class DetailsSnapshot(
    val movie: MovieEntity,
    val details: ContentDetailsEntity,
    val cast: List<CastMemberEntity>,
    val seasons: List<SeasonEntity>,
) {
    fun toDomain(): ContentDetails = ContentDetails(
        movie = movie.toDomain(),
        cast = cast.map(CastMemberEntity::toDomain),
        seasons = seasons.map(SeasonEntity::toDomain),
        updatedAtEpochMilliseconds = details.updatedAtEpochMilliseconds,
    )
}

internal fun ItemDetailsResponse.toSnapshotOrNull(
    fallbackSubjectId: String,
    fallbackDetailPath: String,
    nowEpochMilliseconds: Long,
): DetailsSnapshot? {
    val subject = data?.subject ?: return null
    val domainMovie = subject
        .copy(
            subjectId = subject.subjectId.ifBlank { fallbackSubjectId },
            detailPath = subject.detailPath.ifBlank { fallbackDetailPath },
        )
        .toDomainOrNull()
        ?: return null

    val movie = domainMovie.toEntity(nowEpochMilliseconds)
    val details = ContentDetailsEntity(
        subjectId = movie.subjectId,
        updatedAtEpochMilliseconds = nowEpochMilliseconds,
    )
    val cast = data.stars
        .filter { it.staffId.isNotBlank() && it.name.isNotBlank() }
        .mapIndexed { index, star ->
            CastMemberEntity(
                subjectId = movie.subjectId,
                staffId = star.staffId,
                name = star.name,
                character = star.character?.takeIf(String::isNotBlank),
                avatarUrl = star.avatarUrl.secureHttpUrlOrNull(),
                position = index,
            )
        }
    val seasons = data.resource?.seasons
        .orEmpty()
        .filter { it.se > 0 && it.maxEp > 0 }
        .map { season ->
            SeasonEntity(
                subjectId = movie.subjectId,
                number = season.se,
                episodeCount = season.maxEp,
                availableResolutions = season.resolutions
                    .map { it.resolution }
                    .filter { it > 0 }
                    .distinct()
                    .sorted(),
            )
        }

    return DetailsSnapshot(movie, details, cast, seasons)
}
