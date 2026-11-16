package com.placeverify.domain.repository

import com.placeverify.common.Resource
import com.placeverify.data.local.UserPreferences
import com.placeverify.domain.models.UserProfile
import kotlinx.coroutines.flow.Flow

interface UserRepository {

    fun getUserProfile(forceRefresh: Boolean = false): Flow<Resource<UserProfile>>

    suspend fun updateUserProfile(profile: UserProfile): Resource<UserProfile>

    suspend fun updateFcmToken(token: String): Resource<Unit>

    fun getPreferences(): Flow<UserPreferences>

    suspend fun saveAuthToken(token: String?)

    suspend fun setDarkTheme(enabled: Boolean?)

    suspend fun setNotifyNewDrives(enabled: Boolean): Resource<UserProfile>

    suspend fun markNotificationPermissionAsked()

    suspend fun signOut()
}

