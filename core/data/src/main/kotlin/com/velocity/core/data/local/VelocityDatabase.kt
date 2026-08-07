package com.velocity.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.velocity.core.data.local.dao.DetailsDao
import com.velocity.core.data.local.dao.LibraryDao
import com.velocity.core.data.local.dao.MovieDao
import com.velocity.core.data.local.dao.SearchDao
import com.velocity.core.data.local.entity.CastMemberEntity
import com.velocity.core.data.local.entity.ContentDetailsEntity
import com.velocity.core.data.local.entity.DownloadEntity
import com.velocity.core.data.local.entity.FeedEntryEntity
import com.velocity.core.data.local.entity.MovieEntity
import com.velocity.core.data.local.entity.PlaybackProgressEntity
import com.velocity.core.data.local.entity.SearchPageEntity
import com.velocity.core.data.local.entity.SearchResultEntity
import com.velocity.core.data.local.entity.SeasonEntity
import com.velocity.core.data.local.entity.WatchlistEntity

@Database(
    entities = [
        MovieEntity::class,
        FeedEntryEntity::class,
        SearchResultEntity::class,
        SearchPageEntity::class,
        ContentDetailsEntity::class,
        CastMemberEntity::class,
        SeasonEntity::class,
        WatchlistEntity::class,
        PlaybackProgressEntity::class,
        DownloadEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(RoomConverters::class)
abstract class VelocityDatabase : RoomDatabase() {
    abstract fun movieDao(): MovieDao
    abstract fun searchDao(): SearchDao
    abstract fun detailsDao(): DetailsDao
    abstract fun libraryDao(): LibraryDao
}
