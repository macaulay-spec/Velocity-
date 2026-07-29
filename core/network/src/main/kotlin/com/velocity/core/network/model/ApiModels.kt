package com.velocity.core.network.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class MovieSearchResponse(
    val status: Boolean = false,
    val statusCode: Int = 0,
    val endpoint: String? = null,
    val query: String? = null,
    val subjectType: String? = null,
    val page: Int = 1,
    val perPage: Int = 24,
    val data: SearchDataDto? = null,
    val error: String? = null,
    val message: String? = null,
)

@Serializable
data class SearchDataDto(
    val pager: PagerDto? = null,
    val items: List<SubjectDto> = emptyList(),
)

@Serializable
data class TrendingResponse(
    val status: Boolean = false,
    val statusCode: Int = 0,
    val endpoint: String? = null,
    val page: Int = 0,
    val perPage: Int = 18,
    val data: TrendingDataDto? = null,
    val error: String? = null,
    val message: String? = null,
)

@Serializable
data class TrendingDataDto(
    val subjectList: List<SubjectDto> = emptyList(),
    val pager: PagerDto? = null,
)

@Serializable
data class HotMoviesSeriesResponse(
    val status: Boolean = false,
    val statusCode: Int = 0,
    val endpoint: String? = null,
    val data: HotMoviesSeriesDataDto? = null,
    val error: String? = null,
    val message: String? = null,
)

@Serializable
data class HotMoviesSeriesDataDto(
    val movie: List<SubjectDto> = emptyList(),
    val tv: List<SubjectDto> = emptyList(),
)

@Serializable
data class PagerDto(
    val hasMore: Boolean = false,
    val nextPage: JsonElement? = null,
    val page: JsonElement? = null,
    val perPage: Int? = null,
    val totalCount: Long? = null,
)

@Serializable
data class SubjectDto(
    val subjectId: String = "",
    val subjectType: Int? = null,
    val title: String = "",
    val description: String? = null,
    val releaseDate: String? = null,
    val duration: Long? = null,
    val genre: String? = null,
    val cover: ImageDto? = null,
    val countryName: String? = null,
    val imdbRatingValue: JsonElement? = null,
    val subtitles: String? = null,
    val hasResource: Boolean = false,
    val detailPath: String = "",
    val imdbRatingCount: Long? = null,
    val stills: ImageDto? = null,
    val season: Int? = null,
)

@Serializable
data class ImageDto(
    val url: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val format: String? = null,
    val thumbnail: String? = null,
    val blurHash: String? = null,
)

@Serializable
data class MediaResolution(
    val status: Boolean = false,
    val statusCode: Int = 0,
    val endpoint: String? = null,
    val subjectId: String = "",
    val detailPath: String = "",
    val season: Int = 0,
    val episode: Int = 0,
    val data: MediaResolutionDataDto? = null,
    val error: String? = null,
    val message: String? = null,
)

@Serializable
data class MediaResolutionDataDto(
    val downloads: MediaPayloadEnvelopeDto? = null,
    val subtitles: MediaPayloadEnvelopeDto? = null,
)

@Serializable
data class MediaPayloadEnvelopeDto(
    val code: Int? = null,
    val message: String? = null,
    val data: MediaPayloadDto? = null,
)

@Serializable
data class MediaPayloadDto(
    val downloads: List<MediaDownloadDto> = emptyList(),
    val captions: List<CaptionDto> = emptyList(),
    val limited: Boolean = false,
    val limitedCode: String? = null,
    val freeNum: Int? = null,
    val hasResource: Boolean = false,
)

@Serializable
data class MediaDownloadDto(
    val id: String = "",
    val url: String = "",
    val resolution: Int? = null,
    val size: JsonElement? = null,
)

@Serializable
data class CaptionDto(
    val id: String = "",
    @SerialName("lan") val languageCode: String = "",
    @SerialName("lanName") val languageName: String = "",
    val url: String = "",
    val size: JsonElement? = null,
    val delay: Long = 0,
)

@Serializable
data class MetadataMoviesResponse(
    val status: Boolean = false,
    val statusCode: Int = 0,
    val data: MetadataMoviesDataDto? = null,
    val error: String? = null,
    val message: String? = null,
)

@Serializable
data class MetadataMoviesDataDto(
    val source: String? = null,
    val query: String? = null,
    val page: Int = 1,
    val totalPages: Int = 0,
    val totalResults: Long = 0,
    val count: Int = 0,
    val movies: List<MetadataMovieDto> = emptyList(),
)

@Serializable
data class MetadataMovieDto(
    val id: Long,
    val title: String,
    val year: String? = null,
    val releaseDate: String? = null,
    val type: String? = null,
    val rating: Double? = null,
    val popularity: Double? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    val overview: String? = null,
    val source: String? = null,
)
