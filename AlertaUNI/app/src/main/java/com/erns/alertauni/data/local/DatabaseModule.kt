package com.erns.alertauni.data.local

import android.content.Context
import androidx.room.*
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        return AppDatabase.getInstance(context)
    }

    @Provides
    fun providePostDraftDao(
        database: AppDatabase
    ): PostDraftDao {
        return database.postDraftDao()
    }

    @Provides
    fun providePendingPostDao(
        database: AppDatabase
    ): PendingPostDao {
        return database.pendingPostDao()
    }

    @Provides
    fun provideNotificacionDao(
        database: AppDatabase
    ): NotificacionDao {
        return database.notificacionDao()
    }
}