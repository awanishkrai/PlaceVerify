package com.placeverify.domain.repository

import com.placeverify.common.Resource
import com.placeverify.domain.models.ApplicationEntry
import com.placeverify.domain.models.ApplicationStatus
import com.placeverify.domain.models.Post
import kotlinx.coroutines.flow.Flow

interface ApplicationRepository {

    fun getApplications(
        statusFilter: ApplicationStatus? = null,
        forceRefresh: Boolean = false
    ): Flow<Resource<List<ApplicationEntry>>>

    fun observeApplicationForPost(postId: String): Flow<ApplicationEntry?>

    suspend fun upsertApplication(
        post: Post,
        status: ApplicationStatus,
        note: String
    ): Resource<ApplicationEntry>

    suspend fun deleteApplication(postId: String): Resource<Unit>

    suspend fun syncPendingChanges(): Boolean
}
