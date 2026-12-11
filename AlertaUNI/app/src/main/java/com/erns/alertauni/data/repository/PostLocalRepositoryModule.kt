package com.erns.alertauni.data.repository

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PostLocalRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindPostLocalRepository(
        implementation: PostLocalRepositoryImpl
    ): PostLocalRepository

    @Binds
    abstract fun bindPendingPostRemoteRepository(
        impl: PendingPostRemoteRepositoryImpl
    ): PendingPostRemoteRepository
}