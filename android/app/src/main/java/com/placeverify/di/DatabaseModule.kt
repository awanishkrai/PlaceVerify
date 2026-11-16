package com.placeverify.di

import android.content.Context
import androidx.room.Room
import com.placeverify.data.local.PlaceVerifyDatabase
import com.placeverify.data.local.dao.ApplicationDao
import com.placeverify.data.local.dao.PostDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PlaceVerifyDatabase {
        return Room.databaseBuilder(
            context,
            PlaceVerifyDatabase::class.java,
            "placeverify_db"
        )
            .addMigrations(PlaceVerifyDatabase.MIGRATION_1_2)
            .build()
    }

    @Provides
    @Singleton
    fun providePostDao(database: PlaceVerifyDatabase): PostDao {
        return database.postDao()
    }

    @Provides
    @Singleton
    fun provideApplicationDao(database: PlaceVerifyDatabase): ApplicationDao {
        return database.applicationDao()
    }
}
