package com.velocity.core.data.di

import android.content.Context
import androidx.room.Room
import com.velocity.core.data.local.DatabasePassphraseProvider
import com.velocity.core.data.local.VelocityDatabase
import com.velocity.core.data.local.dao.DetailsDao
import com.velocity.core.data.local.dao.LibraryDao
import com.velocity.core.data.local.dao.MovieDao
import com.velocity.core.data.local.dao.SearchDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        passphraseProvider: DatabasePassphraseProvider,
    ): VelocityDatabase {
        System.loadLibrary("sqlcipher")
        val factory = SupportOpenHelperFactory(
            passphraseProvider.getOrCreate().copyOf(),
            null,
            true,
        )
        return Room.databaseBuilder(
            context,
            VelocityDatabase::class.java,
            "velocity.db",
        )
            .openHelperFactory(factory)
            .build()
    }

    @Provides
    fun provideMovieDao(database: VelocityDatabase): MovieDao = database.movieDao()

    @Provides
    fun provideSearchDao(database: VelocityDatabase): SearchDao = database.searchDao()

    @Provides
    fun provideDetailsDao(database: VelocityDatabase): DetailsDao = database.detailsDao()

    @Provides
    fun provideLibraryDao(database: VelocityDatabase): LibraryDao = database.libraryDao()
}
