package com.velocity.core.data.mapper

import com.velocity.core.domain.model.MediaFormat
import com.velocity.core.domain.model.MediaResolution as DomainMediaResolution
import com.velocity.core.domain.model.MediaSource
import com.velocity.core.domain.model.SignedMediaUrl
import com.velocity.core.domain.model.Subtitle
import com.velocity.core.domain.model.SubtitleFormat
import com.velocity.core.network.model.CaptionDto
import com.velocity.core.network.model.MediaDownloadDto
import com.velocity.core.network.model.MediaPayloadDto
import com.velocity.core.network.model.MediaResolution
import java.net.URI

internal fun MediaResolution.toDomainOrNull(
    nowEpochMilliseconds: Long,
): DomainMediaResolution? {
    if (subjectId.isBlank() || detailPath.isBlank()) return null

    val payloads = listOfNotNull(
        data?.downloads?.data,
        data?.subtitles?.data,
    )

    val sources = payloads
        .flatMap(MediaPayloadDto::downloads)
        .distinctBy { it.id.ifBlank { it.url.substringBefore('?') } }
        .mapNotNull(MediaDownloadDto::toDomainOrNull)
        .filter { source ->
            source.expiresAtEpochSeconds?.let { expiry ->
                expiry > (nowEpochMilliseconds / 1_000L) + EXPIRY_SAFETY_WINDOW_SECONDS
            } != false
        }
        .sortedWith(compareByDescending<MediaSource> { it.resolutionHeight ?: 0 }.thenBy { it.id })

    // The corrected contract explicitly requires the highest quality direct MP4.
    val selectedSource = sources
        .asSequence()
        .filter { it.format == MediaFormat.MP4 }
        .maxWithOrNull(compareBy<MediaSource> { it.resolutionHeight ?: 0 }.thenBy { it.sizeBytes ?: 0 })
        ?: return null

    val captions = payloads
        .flatMap(MediaPayloadDto::captions)
        .distinctBy { it.id.ifBlank { it.url.substringBefore('?') } }
        .mapNotNull(CaptionDto::toDomainOrNull)
        .sortedWith(compareBy<Subtitle> { it.displayName }.thenBy { it.id })

    return DomainMediaResolution(
        subjectId = subjectId,
        detailPath = detailPath,
        season = season,
        episode = episode,
        selectedSource = selectedSource,
        sources = sources,
        subtitles = captions,
        resolvedAtEpochMilliseconds = nowEpochMilliseconds,
    )
}

private fun MediaDownloadDto.toDomainOrNull(): MediaSource? {
    val parsed = url.toSecureUriOrNull() ?: return null
    val format = parsed.path.mediaFormat()
    if (format == MediaFormat.UNKNOWN) return null

    return MediaSource(
        id = id,
        url = SignedMediaUrl(url),
        resolutionHeight = resolution?.takeIf { it > 0 },
        sizeBytes = size.asLongOrNull()?.takeIf { it >= 0 },
        format = format,
        expiresAtEpochSeconds = parsed.expirationEpochSeconds(),
    )
}

private fun CaptionDto.toDomainOrNull(): Subtitle? {
    val parsed = url.toSecureUriOrNull() ?: return null
    val format = parsed.path.subtitleFormat()
    if (format != SubtitleFormat.SRT) return null

    return Subtitle(
        id = id,
        languageCode = languageCode.ifBlank { "und" },
        displayName = languageName.ifBlank { languageCode.ifBlank { "Unknown" } },
        url = SignedMediaUrl(url),
        sizeBytes = size.asLongOrNull()?.takeIf { it >= 0 },
        delayMilliseconds = delay,
        format = format,
    )
}

private fun String.toSecureUriOrNull(): URI? =
    runCatching { URI(this) }
        .getOrNull()
        ?.takeIf { uri ->
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        }

private fun String?.mediaFormat(): MediaFormat = when (this?.substringAfterLast('.')?.lowercase()) {
    "mp4" -> MediaFormat.MP4
    "m3u8" -> MediaFormat.HLS
    else -> MediaFormat.UNKNOWN
}

private fun String?.subtitleFormat(): SubtitleFormat = when (this?.substringAfterLast('.')?.lowercase()) {
    "srt" -> SubtitleFormat.SRT
    "vtt" -> SubtitleFormat.WEB_VTT
    else -> SubtitleFormat.UNKNOWN
}

private const val EXPIRY_SAFETY_WINDOW_SECONDS = 30L

private fun URI.expirationEpochSeconds(): Long? {
    val queryValues = rawQuery
        ?.split('&')
        ?.mapNotNull { part ->
            val separator = part.indexOf('=')
            if (separator <= 0) null else part.substring(0, separator) to part.substring(separator + 1)
        }
        ?.toMap()
        .orEmpty()

    return sequenceOf("t", "Expires", "expires")
        .mapNotNull { queryValues[it]?.toLongOrNull() }
        .firstOrNull()
}
