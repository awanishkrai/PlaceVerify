package com.placeverify.di

import com.placeverify.data.repository.ApplicationRepositoryImpl
import com.placeverify.data.repository.PostRepositoryImpl
import com.placeverify.data.repository.UserRepositoryImpl
import com.placeverify.domain.repository.ApplicationRepository
import com.placeverify.domain.repository.PostRepository
import com.placeverify.domain.repository.UserRepository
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
    abstract fun bindPostRepository(
        postRepositoryImpl: PostRepositoryImpl
    ): PostRepository

    @Binds
    @Singleton
    abstract fun bindUserRepository(
        userRepositoryImpl: UserRepositoryImpl
    ): UserRepository

    @Binds
    @Singleton
    abstract fun bindApplicationRepository(
        applicationRepositoryImpl: ApplicationRepositoryImpl
    ): ApplicationRepository
}

