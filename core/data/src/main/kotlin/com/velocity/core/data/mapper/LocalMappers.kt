package com.velocity.core.data.mapper

import com.velocity.core.data.local.entity.CastMemberEntity
import com.velocity.core.data.local.entity.DownloadEntity
import com.velocity.core.data.local.entity.MovieEntity
import com.velocity.core.data.local.entity.SeasonEntity
import com.velocity.core.domain.model.CastMember
import com.velocity.core.domain.model.DownloadRecord
import com.velocity.core.domain.model.DownloadStatus
import com.velocity.core.domain.model.Movie
import com.velocity.core.domain.model.Season
import com.velocity.core.domain.model.SubjectType

internal fun Movie.toEntity(updatedAtEpochMilliseconds: Long): MovieEntity = MovieEntity(
    subjectId = subjectId,
    detailPath = detailPath,
    title = title,
    subjectType = type.apiValue ?: -1,
    description = description,
    releaseDate = releaseDate,
    durationSeconds = durationSeconds,
    genres = genres,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    country = country,
    rating = rating,
    ratingCount = ratingCount,
    subtitleLanguages = availableSubtitleLanguages,
    hasResource = hasResource,
    updatedAtEpochMilliseconds = updatedAtEpochMilliseconds,
)

internal fun MovieEntity.toDomain(): Movie = Movie(
    subjectId = subjectId,
    detailPath = detailPath,
    title = title,
    type = SubjectType.fromApiValue(subjectType),
    description = description,
    releaseDate = releaseDate,
    durationSeconds = durationSeconds,
    genres = genres,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    country = country,
    rating = rating,
    ratingCount = ratingCount,
    availableSubtitleLanguages = subtitleLanguages,
    hasResource = hasResource,
)

internal fun CastMemberEntity.toDomain(): CastMember = CastMember(
    staffId = staffId,
    name = name,
    character = character,
    avatarUrl = avatarUrl,
)

internal fun SeasonEntity.toDomain(): Season = Season(
    number = number,
    episodeCount = episodeCount,
    availableResolutions = availableResolutions,
)

internal fun DownloadEntity.toDomain(): DownloadRecord = DownloadRecord(
    subjectId = subjectId,
    title = title,
    posterUrl = posterUrl,
    status = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.FAILED),
    progress = progress.coerceIn(0f, 1f),
    localPath = localPath,
    updatedAtEpochMilliseconds = updatedAtEpochMilliseconds,
)
