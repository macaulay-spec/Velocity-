package com.velocity.core.data.mapper

import com.velocity.core.domain.model.Movie
import com.velocity.core.domain.model.SubjectType
import com.velocity.core.network.model.SubjectDto
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

internal fun SubjectDto.toDomainOrNull(): Movie? {
    if (subjectId.isBlank() || detailPath.isBlank() || title.isBlank()) return null

    return Movie(
        subjectId = subjectId,
        detailPath = detailPath,
        title = title.trim(),
        type = SubjectType.fromApiValue(subjectType),
        description = description?.trim()?.takeIf(String::isNotEmpty),
        releaseDate = releaseDate?.takeIf(String::isNotBlank),
        durationSeconds = duration?.takeIf { it > 0 },
        genres = genre.toCsvValues(),
        posterUrl = cover?.url.secureHttpUrlOrNull(),
        backdropUrl = stills?.url.secureHttpUrlOrNull(),
        country = countryName?.trim()?.takeIf(String::isNotEmpty),
        rating = imdbRatingValue.asDoubleOrNull(),
        ratingCount = imdbRatingCount?.takeIf { it >= 0 },
        availableSubtitleLanguages = subtitles.toCsvValues(),
        hasResource = hasResource,
    )
}

internal fun JsonElement?.asLongOrNull(): Long? =
    (this as? JsonPrimitive)?.let { it.longOrNull ?: it.content.toLongOrNull() }

private fun JsonElement?.asDoubleOrNull(): Double? =
    (this as? JsonPrimitive)?.let { it.doubleOrNull ?: it.content.toDoubleOrNull() }

private fun String?.toCsvValues(): List<String> = this
    ?.split(',')
    ?.map(String::trim)
    ?.filter(String::isNotEmpty)
    ?.distinct()
    .orEmpty()

internal fun String?.secureHttpUrlOrNull(): String? {
    val value = this?.trim()?.takeIf(String::isNotEmpty) ?: return null
    val uri = runCatching { java.net.URI(value) }.getOrNull() ?: return null
    return value.takeIf { uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() }
}
