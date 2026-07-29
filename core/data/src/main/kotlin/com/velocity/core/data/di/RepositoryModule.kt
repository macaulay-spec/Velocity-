package com.velocity.core.data.di

import com.velocity.core.data.repository.CatalogRepositoryImpl
import com.velocity.core.data.repository.LibraryRepositoryImpl
import com.velocity.core.data.repository.MediaResolverRepositoryImpl
import com.velocity.core.domain.repository.CatalogRepository
import com.velocity.core.domain.repository.LibraryRepository
import com.velocity.core.domain.repository.MediaResolverRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindMediaResolverRepository(
        implementation: MediaResolverRepositoryImpl,
    ): MediaResolverRepository

    @Binds
    @Singleton
    abstract fun bindCatalogRepository(
        implementation: CatalogRepositoryImpl,
    ): CatalogRepository

    @Binds
    @Singleton
    abstract fun bindLibraryRepository(
        implementation: LibraryRepositoryImpl,
    ): LibraryRepository
}
