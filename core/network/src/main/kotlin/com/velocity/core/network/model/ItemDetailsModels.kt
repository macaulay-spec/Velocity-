package com.velocity.core.network.model

import kotlinx.serialization.Serializable

@Serializable
data class ItemDetailsResponse(
    val status: Boolean = false,
    val statusCode: Int = 0,
    val endpoint: String? = null,
    val subjectId: String = "",
    val data: ItemDetailsDataDto? = null,
    val error: String? = null,
    val message: String? = null,
)

@Serializable
data class ItemDetailsDataDto(
    val subject: SubjectDto? = null,
    val stars: List<CastMemberDto> = emptyList(),
    val resource: ResourceDto? = null,
)

@Serializable
data class CastMemberDto(
    val staffId: String = "",
    val name: String = "",
    val character: String? = null,
    val avatarUrl: String? = null,
    val detailPath: String? = null,
)

@Serializable
data class ResourceDto(
    val seasons: List<SeasonDto> = emptyList(),
    val source: String? = null,
)

@Serializable
data class SeasonDto(
    val se: Int = 0,
    val maxEp: Int = 0,
    val resolutions: List<ResolutionAvailabilityDto> = emptyList(),
)

@Serializable
data class ResolutionAvailabilityDto(
    val resolution: Int = 0,
    val epNum: Int = 0,
)
