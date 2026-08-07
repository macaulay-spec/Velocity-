package com.velocity.core.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Relation

@Entity(tableName = "movies")
data class MovieEntity(
    @androidx.room.PrimaryKey val subjectId: String,
    val detailPath: String,
    val title: String,
    val subjectType: Int,
    val description: String?,
    val releaseDate: String?,
    val durationSeconds: Long?,
    val genres: List<String>,
    val posterUrl: String?,
    val backdropUrl: String?,
    val country: String?,
    val rating: Double?,
    val ratingCount: Long?,
    val subtitleLanguages: List<String>,
    val hasResource: Boolean,
    val updatedAtEpochMilliseconds: Long,
)

@Entity(
    tableName = "feed_entries",
    primaryKeys = ["feed", "subjectId"],
    foreignKeys = [
        ForeignKey(
            entity = MovieEntity::class,
            parentColumns = ["subjectId"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("subjectId"), Index(value = ["feed", "position"])],
)
data class FeedEntryEntity(
    val feed: String,
    val subjectId: String,
    val position: Int,
)

@Entity(
    tableName = "search_results",
    primaryKeys = ["queryKey", "subjectId"],
    foreignKeys = [
        ForeignKey(
            entity = MovieEntity::class,
            parentColumns = ["subjectId"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("subjectId"), Index(value = ["queryKey", "position"])],
)
data class SearchResultEntity(
    val queryKey: String,
    val subjectId: String,
    val page: Int,
    val position: Int,
    val updatedAtEpochMilliseconds: Long,
)

@Entity(
    tableName = "search_pages",
    primaryKeys = ["queryKey", "page"],
    indices = [Index("queryKey")],
)
data class SearchPageEntity(
    val queryKey: String,
    val page: Int,
    val endOfPaginationReached: Boolean,
    val updatedAtEpochMilliseconds: Long,
)

@Entity(
    tableName = "content_details",
    foreignKeys = [
        ForeignKey(
            entity = MovieEntity::class,
            parentColumns = ["subjectId"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ContentDetailsEntity(
    @androidx.room.PrimaryKey val subjectId: String,
    val updatedAtEpochMilliseconds: Long,
)

@Entity(
    tableName = "cast_members",
    primaryKeys = ["subjectId", "staffId"],
    foreignKeys = [
        ForeignKey(
            entity = ContentDetailsEntity::class,
            parentColumns = ["subjectId"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("subjectId")],
)
data class CastMemberEntity(
    val subjectId: String,
    val staffId: String,
    val name: String,
    val character: String?,
    val avatarUrl: String?,
    val position: Int,
)

@Entity(
    tableName = "seasons",
    primaryKeys = ["subjectId", "number"],
    foreignKeys = [
        ForeignKey(
            entity = ContentDetailsEntity::class,
            parentColumns = ["subjectId"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("subjectId")],
)
data class SeasonEntity(
    val subjectId: String,
    val number: Int,
    val episodeCount: Int,
    val availableResolutions: List<Int>,
)

@Entity(
    tableName = "watchlist",
    foreignKeys = [
        ForeignKey(
            entity = MovieEntity::class,
            parentColumns = ["subjectId"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class WatchlistEntity(
    @androidx.room.PrimaryKey val subjectId: String,
    val addedAtEpochMilliseconds: Long,
)

@Entity(
    tableName = "playback_progress",
    foreignKeys = [
        ForeignKey(
            entity = MovieEntity::class,
            parentColumns = ["subjectId"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class PlaybackProgressEntity(
    @androidx.room.PrimaryKey val subjectId: String,
    val season: Int,
    val episode: Int,
    val positionMilliseconds: Long,
    val durationMilliseconds: Long,
    val updatedAtEpochMilliseconds: Long,
)

data class ProgressWithMovie(
    @Embedded val progress: PlaybackProgressEntity,
    @Relation(
        parentColumn = "subjectId",
        entityColumn = "subjectId",
    )
    val movie: MovieEntity,
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @androidx.room.PrimaryKey val subjectId: String,
    val title: String,
    val posterUrl: String?,
    val status: String,
    val progress: Float,
    val localPath: String?,
    val updatedAtEpochMilliseconds: Long,
)
