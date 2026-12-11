package com.englishflow.core.datastore.di

import com.englishflow.core.datastore.DataStoreUserPreferencesDataSource
import com.englishflow.core.datastore.UserPreferencesDataSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataStoreModule {
    @Binds
    @Singleton
    abstract fun bindUserPreferencesDataSource(
        impl: DataStoreUserPreferencesDataSource,
    ): UserPreferencesDataSource
}
