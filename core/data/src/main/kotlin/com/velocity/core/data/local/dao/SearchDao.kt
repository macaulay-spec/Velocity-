package com.velocity.core.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.velocity.core.data.local.entity.MovieEntity
import com.velocity.core.data.local.entity.SearchPageEntity
import com.velocity.core.data.local.entity.SearchResultEntity

@Dao
interface SearchDao {
    @Query(
        """
        SELECT movies.* FROM movies
        INNER JOIN search_results ON movies.subjectId = search_results.subjectId
        WHERE search_results.queryKey = :queryKey
        ORDER BY search_results.position ASC
        """,
    )
    fun pagingSource(queryKey: String): PagingSource<Int, MovieEntity>

    @Query("SELECT MAX(page) FROM search_pages WHERE queryKey = :queryKey")
    suspend fun maxPage(queryKey: String): Int?

    @Query("SELECT MAX(updatedAtEpochMilliseconds) FROM search_pages WHERE queryKey = :queryKey")
    suspend fun latestUpdate(queryKey: String): Long?

    @Query("SELECT COUNT(*) FROM search_results WHERE queryKey = :queryKey")
    suspend fun count(queryKey: String): Int

    @Query("DELETE FROM search_results WHERE queryKey = :queryKey")
    suspend fun clearResults(queryKey: String)

    @Query("DELETE FROM search_pages WHERE queryKey = :queryKey")
    suspend fun clearPages(queryKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(results: List<SearchResultEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPage(page: SearchPageEntity)
}
