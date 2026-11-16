package com.placeverify.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.placeverify.domain.models.UserProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

data class UserPreferences(
    val authToken: String?,
    val userId: String?,
    val email: String?,
    val branch: String,
    val batch: Int?,
    val cgpa: Double?,
    val skills: List<String>,
    val isModerator: Boolean,
    val fcmToken: String,
    val isDarkTheme: Boolean?,
    val notificationsEnabled: Boolean,
    val notifyNewDrives: Boolean = true,
    val notificationPermissionAsked: Boolean = false
)

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        val KEY_AUTH_TOKEN = stringPreferencesKey("auth_token")
        val KEY_USER_ID = stringPreferencesKey("user_id")
        val KEY_EMAIL = stringPreferencesKey("email")
        val KEY_BRANCH = stringPreferencesKey("branch")
        val KEY_BATCH = intPreferencesKey("batch")
        val KEY_CGPA = doublePreferencesKey("cgpa")
        val KEY_SKILLS = stringPreferencesKey("skills")
        val KEY_IS_MODERATOR = booleanPreferencesKey("is_moderator")
        val KEY_FCM_TOKEN = stringPreferencesKey("fcm_token")
        val KEY_DARK_THEME = booleanPreferencesKey("dark_theme")
        val KEY_NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val KEY_NOTIFY_NEW_DRIVES = booleanPreferencesKey("notify_new_drives")
        val KEY_NOTIFICATION_PERMISSION_ASKED = booleanPreferencesKey("notification_permission_asked")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { pref ->
        val skillsStr = pref[KEY_SKILLS] ?: ""
        val skillsList = if (skillsStr.isBlank()) emptyList() else skillsStr.split(",")

        UserPreferences(
            authToken = pref[KEY_AUTH_TOKEN],
            userId = pref[KEY_USER_ID],
            email = pref[KEY_EMAIL],
            branch = pref[KEY_BRANCH] ?: "",
            batch = pref[KEY_BATCH],
            cgpa = pref[KEY_CGPA],
            skills = skillsList,
            isModerator = pref[KEY_IS_MODERATOR] ?: false,
            fcmToken = pref[KEY_FCM_TOKEN] ?: "",
            isDarkTheme = pref[KEY_DARK_THEME],
            notificationsEnabled = pref[KEY_NOTIFICATIONS] ?: true,
            notifyNewDrives = pref[KEY_NOTIFY_NEW_DRIVES] ?: true,
            notificationPermissionAsked = pref[KEY_NOTIFICATION_PERMISSION_ASKED] ?: false
        )
    }

    suspend fun getAuthToken(): String? {
        return context.dataStore.data.first()[KEY_AUTH_TOKEN]
    }

    suspend fun saveAuthToken(token: String?) {
        context.dataStore.edit { pref ->
            if (token != null) {
                pref[KEY_AUTH_TOKEN] = token
            } else {
                pref.remove(KEY_AUTH_TOKEN)
            }
        }
    }

    suspend fun saveUserProfile(profile: UserProfile) {
        context.dataStore.edit { pref ->
            pref[KEY_USER_ID] = profile.id
            pref[KEY_EMAIL] = profile.email
            pref[KEY_BRANCH] = profile.branch
            profile.batch?.let { pref[KEY_BATCH] = it } ?: pref.remove(KEY_BATCH)
            profile.cgpa?.let { pref[KEY_CGPA] = it } ?: pref.remove(KEY_CGPA)
            pref[KEY_SKILLS] = profile.skills.joinToString(",")
            pref[KEY_IS_MODERATOR] = profile.isModerator
            pref[KEY_NOTIFY_NEW_DRIVES] = profile.notifyNewDrives
            pref[KEY_FCM_TOKEN] = profile.fcmToken
        }
    }

    suspend fun saveFcmToken(token: String) {
        context.dataStore.edit { pref ->
            pref[KEY_FCM_TOKEN] = token
        }
    }

    suspend fun setNotifyNewDrives(enabled: Boolean) {
        context.dataStore.edit { pref ->
            pref[KEY_NOTIFY_NEW_DRIVES] = enabled
        }
    }

    suspend fun setNotificationPermissionAsked(asked: Boolean) {
        context.dataStore.edit { pref ->
            pref[KEY_NOTIFICATION_PERMISSION_ASKED] = asked
        }
    }

    suspend fun setDarkTheme(enabled: Boolean?) {
        context.dataStore.edit { pref ->
            if (enabled != null) {
                pref[KEY_DARK_THEME] = enabled
            } else {
                pref.remove(KEY_DARK_THEME)
            }
        }
    }

    suspend fun clear() {
        context.dataStore.edit { it.clear() }
    }
}

