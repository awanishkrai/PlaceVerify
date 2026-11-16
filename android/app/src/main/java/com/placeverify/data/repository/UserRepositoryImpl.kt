package com.placeverify.data.repository

import com.placeverify.common.Resource
import com.placeverify.data.local.UserPreferences
import com.placeverify.data.local.UserPreferencesDataStore
import com.placeverify.data.mappers.PostMappers
import com.placeverify.data.models.FCMTokenRequestDto
import com.placeverify.data.remote.ApiService
import com.placeverify.domain.models.UserProfile
import com.placeverify.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val preferencesDataStore: UserPreferencesDataStore
) : UserRepository {

    override fun getUserProfile(forceRefresh: Boolean): Flow<Resource<UserProfile>> = flow {
        val prefs = preferencesDataStore.userPreferencesFlow.first()
        val cached = UserProfile(
            id = prefs.userId ?: "",
            firebaseUid = prefs.userId ?: "",
            email = prefs.email ?: "",
            branch = prefs.branch,
            batch = prefs.batch,
            cgpa = prefs.cgpa,
            skills = prefs.skills,
            isModerator = prefs.isModerator,
            notifyNewDrives = prefs.notifyNewDrives,
            fcmToken = prefs.fcmToken
        )
        emit(Resource.Loading(cached))

        try {
            val response = apiService.getUserProfile()
            if (response.isSuccessful && response.body() != null) {
                val profile = PostMappers.userProfileDtoToDomain(response.body()!!)
                preferencesDataStore.saveUserProfile(profile)
                emit(Resource.Success(profile))
            } else {
                emit(Resource.Success(cached, isOffline = true))
            }
        } catch (e: IOException) {
            emit(Resource.Success(cached, isOffline = true))
        } catch (e: Exception) {
            emit(Resource.Error(e.localizedMessage ?: "Failed to load profile.", data = cached))
        }
    }

    override suspend fun updateUserProfile(profile: UserProfile): Resource<UserProfile> {
        return try {
            val dto = PostMappers.userProfileDomainToDto(profile)
            val response = apiService.updateUserProfile(dto)
            if (response.isSuccessful && response.body() != null) {
                val updated = PostMappers.userProfileDtoToDomain(response.body()!!)
                preferencesDataStore.saveUserProfile(updated)
                Resource.Success(updated)
            } else {
                Resource.Error(response.errorBody()?.string() ?: "Failed to update profile.")
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Network error updating student profile.")
        }
    }

    override suspend fun updateFcmToken(token: String): Resource<Unit> {
        preferencesDataStore.saveFcmToken(token)
        return try {
            val response = apiService.updateFcmToken(FCMTokenRequestDto(fcmToken = token))
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                Resource.Error("Failed to register FCM token with backend.")
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Network error sending push token.")
        }
    }

    override fun getPreferences(): Flow<UserPreferences> {
        return preferencesDataStore.userPreferencesFlow
    }

    override suspend fun saveAuthToken(token: String?) {
        preferencesDataStore.saveAuthToken(token)
    }

    override suspend fun setDarkTheme(enabled: Boolean?) {
        preferencesDataStore.setDarkTheme(enabled)
    }

    override suspend fun setNotifyNewDrives(enabled: Boolean): Resource<UserProfile> {
        preferencesDataStore.setNotifyNewDrives(enabled)
        val prefs = preferencesDataStore.userPreferencesFlow.first()
        val updatedProfile = UserProfile(
            id = prefs.userId ?: "",
            firebaseUid = prefs.userId ?: "",
            email = prefs.email ?: "",
            branch = prefs.branch,
            batch = prefs.batch,
            cgpa = prefs.cgpa,
            skills = prefs.skills,
            isModerator = prefs.isModerator,
            notifyNewDrives = enabled,
            fcmToken = prefs.fcmToken
        )
        return updateUserProfile(updatedProfile)
    }

    override suspend fun markNotificationPermissionAsked() {
        preferencesDataStore.setNotificationPermissionAsked(true)
    }

    override suspend fun signOut() {
        preferencesDataStore.clear()
    }
}

