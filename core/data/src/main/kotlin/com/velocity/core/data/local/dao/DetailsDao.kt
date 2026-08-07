package com.velocity.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.velocity.core.data.local.entity.CastMemberEntity
import com.velocity.core.data.local.entity.ContentDetailsEntity
import com.velocity.core.data.local.entity.SeasonEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DetailsDao {
    @Query("SELECT * FROM content_details WHERE subjectId = :subjectId LIMIT 1")
    fun observeDetails(subjectId: String): Flow<ContentDetailsEntity?>

    @Query("SELECT * FROM cast_members WHERE subjectId = :subjectId ORDER BY position")
    fun observeCast(subjectId: String): Flow<List<CastMemberEntity>>

    @Query("SELECT * FROM seasons WHERE subjectId = :subjectId ORDER BY number")
    fun observeSeasons(subjectId: String): Flow<List<SeasonEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDetails(details: ContentDetailsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCast(cast: List<CastMemberEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeasons(seasons: List<SeasonEntity>)

    @Query("DELETE FROM cast_members WHERE subjectId = :subjectId")
    suspend fun deleteCast(subjectId: String)

    @Query("DELETE FROM seasons WHERE subjectId = :subjectId")
    suspend fun deleteSeasons(subjectId: String)

    @Transaction
    suspend fun replaceDetails(
        details: ContentDetailsEntity,
        cast: List<CastMemberEntity>,
        seasons: List<SeasonEntity>,
    ) {
        upsertDetails(details)
        deleteCast(details.subjectId)
        deleteSeasons(details.subjectId)
        insertCast(cast)
        insertSeasons(seasons)
    }
}
