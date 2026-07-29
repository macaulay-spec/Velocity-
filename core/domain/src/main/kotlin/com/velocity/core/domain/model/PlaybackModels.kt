package com.velocity.core.domain.model

/**
 * A URL returned by the resolver. It is expected to be short-lived and must never be persisted
 * or written to logs. Access [value] only when constructing a Media3 media item.
 */
class SignedMediaUrl(val value: String) {
    override fun equals(other: Any?): Boolean =
        other is SignedMediaUrl && value == other.value

    override fun hashCode(): Int = value.hashCode()

    override fun toString(): String = "SignedMediaUrl([REDACTED])"
}

data class MediaSource(
    val id: String,
    val url: SignedMediaUrl,
    val resolutionHeight: Int?,
    val sizeBytes: Long?,
    val format: MediaFormat,
    val expiresAtEpochSeconds: Long?,
)

enum class MediaFormat {
    MP4,
    HLS,
    UNKNOWN,
}

data class Subtitle(
    val id: String,
    val languageCode: String,
    val displayName: String,
    val url: SignedMediaUrl,
    val sizeBytes: Long?,
    val delayMilliseconds: Long,
    val format: SubtitleFormat,
)

enum class SubtitleFormat {
    SRT,
    WEB_VTT,
    UNKNOWN,
}

data class MediaResolution(
    val subjectId: String,
    val detailPath: String,
    val season: Int,
    val episode: Int,
    val selectedSource: MediaSource,
    val sources: List<MediaSource>,
    val subtitles: List<Subtitle>,
    val resolvedAtEpochMilliseconds: Long,
)

data class PlaybackRequest(
    val subjectId: String,
    val detailPath: String,
    val season: Int = 0,
    val episode: Int = 0,
)

data class SearchAndResolveRequest(
    val query: String,
    val expectedSubjectId: String? = null,
    val expectedReleaseYear: Int? = null,
    val season: Int = 0,
    val episode: Int = 0,
)
