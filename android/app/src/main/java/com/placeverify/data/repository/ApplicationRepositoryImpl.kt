package com.placeverify.data.repository

import android.content.Context
import com.placeverify.common.Resource
import com.placeverify.data.local.dao.ApplicationDao
import com.placeverify.data.local.dao.PostDao
import com.placeverify.data.local.entities.ApplicationEntity
import com.placeverify.data.mappers.ApplicationMappers
import com.placeverify.data.models.ApplicationUpsertRequestDto
import com.placeverify.data.remote.ApiService
import com.placeverify.domain.models.ApplicationEntry
import com.placeverify.domain.models.ApplicationStatus
import com.placeverify.domain.models.Post
import com.placeverify.domain.repository.ApplicationRepository
import com.placeverify.workers.ApplicationSyncScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApplicationRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val applicationDao: ApplicationDao,
    private val postDao: PostDao,
    @ApplicationContext private val context: Context
) : ApplicationRepository {

    override fun getApplications(
        statusFilter: ApplicationStatus?,
        forceRefresh: Boolean
    ): Flow<Resource<List<ApplicationEntry>>> = flow {
        val cachedEntities = if (statusFilter == null) {
            applicationDao.getAllVisible()
        } else {
            applicationDao.getByStatusVisible(statusFilter.apiValue)
        }
        val cachedEntries = cachedEntities.map { ApplicationMappers.entityToDomain(it) }
        emit(Resource.Loading(data = cachedEntries))

        try {
            // Flush any queued offline mutations before pulling fresh remote list
            syncPendingChanges()

            val response = apiService.getApplications(status = statusFilter?.apiValue)
            if (response.isSuccessful && response.body() != null) {
                val remoteDtos = response.body()!!.results
                val pendingPostIds = applicationDao.getPendingSyncEntries().map { it.postId }.toSet()

                val entitiesToUpsert = remoteDtos
                    .filterNot { it.postId in pendingPostIds }
                    .map { ApplicationMappers.dtoToEntity(it, ApplicationEntity.PENDING_NONE) }

                val activeIds = remoteDtos.map { it.postId }
                if (statusFilter == null) {
                    if (activeIds.isEmpty()) {
                        applicationDao.deleteAllSynced()
                    } else {
                        applicationDao.deleteSyncedNotIn(activeIds)
                    }
                } else {
                    if (activeIds.isEmpty()) {
                        applicationDao.deleteAllSyncedForStatus(statusFilter.apiValue)
                    } else {
                        applicationDao.deleteSyncedForStatusNotIn(statusFilter.apiValue, activeIds)
                    }
                }

                if (entitiesToUpsert.isNotEmpty()) {
                    applicationDao.upsertAll(entitiesToUpsert)
                }

                val freshEntities = if (statusFilter == null) {
                    applicationDao.getAllVisible()
                } else {
                    applicationDao.getByStatusVisible(statusFilter.apiValue)
                }
                emit(Resource.Success(freshEntities.map { ApplicationMappers.entityToDomain(it) }, isOffline = false))
            } else {
                emit(
                    Resource.Error(
                        message = response.errorBody()?.string() ?: "Failed to fetch application tracker.",
                        data = cachedEntries,
                        isOffline = true
                    )
                )
            }
        } catch (e: IOException) {
            emit(
                Resource.Error(
                    message = "You are offline. Showing locally cached tracker entries.",
                    data = cachedEntries,
                    isOffline = true
                )
            )
        } catch (e: Exception) {
            emit(
                Resource.Error(
                    message = e.localizedMessage ?: "Failed to load application tracker.",
                    data = cachedEntries,
                    isOffline = false
                )
            )
        }
    }

    override fun observeApplicationForPost(postId: String): Flow<ApplicationEntry?> {
        return applicationDao.observeByPostIdFlow(postId).map { entity ->
            entity?.let { ApplicationMappers.entityToDomain(it) }
        }
    }

    override suspend fun upsertApplication(
        post: Post,
        status: ApplicationStatus,
        note: String
    ): Resource<ApplicationEntry> {
        val cleanNote = note.trim().take(500)
        val optimisticEntity = ApplicationMappers.postToSavedEntity(
            post = post,
            status = status,
            note = cleanNote,
            pendingAction = ApplicationEntity.PENDING_UPSERT
        )
        applicationDao.upsert(optimisticEntity)
        postDao.updateBookmark(post.id, true)

        return try {
            val response = apiService.upsertApplication(
                id = post.id,
                request = ApplicationUpsertRequestDto(status = status.apiValue, note = cleanNote)
            )
            if (response.isSuccessful && response.body() != null) {
                val synced = ApplicationMappers.dtoToEntity(response.body()!!, ApplicationEntity.PENDING_NONE)
                applicationDao.upsert(synced)
                Resource.Success(ApplicationMappers.entityToDomain(synced), isOffline = false)
            } else {
                ApplicationSyncScheduler.enqueueSync(context)
                Resource.Success(ApplicationMappers.entityToDomain(optimisticEntity), isOffline = true)
            }
        } catch (e: IOException) {
            ApplicationSyncScheduler.enqueueSync(context)
            Resource.Success(ApplicationMappers.entityToDomain(optimisticEntity), isOffline = true)
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Failed to update application status.")
        }
    }

    override suspend fun deleteApplication(postId: String): Resource<Unit> {
        val existing = applicationDao.getByPostId(postId)
        postDao.updateBookmark(postId, false)

        if (existing != null) {
            applicationDao.upsert(existing.copy(pendingAction = ApplicationEntity.PENDING_DELETE))
        }

        return try {
            val response = apiService.deleteApplication(postId)
            if (response.isSuccessful) {
                applicationDao.deleteByPostId(postId)
                Resource.Success(Unit, isOffline = false)
            } else {
                ApplicationSyncScheduler.enqueueSync(context)
                Resource.Success(Unit, isOffline = true)
            }
        } catch (e: IOException) {
            ApplicationSyncScheduler.enqueueSync(context)
            Resource.Success(Unit, isOffline = true)
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Failed to remove application entry.")
        }
    }

    override suspend fun syncPendingChanges(): Boolean {
        val pendingList = applicationDao.getPendingSyncEntries()
        if (pendingList.isEmpty()) return true

        var allSucceeded = true
        for (item in pendingList) {
            try {
                when (item.pendingAction) {
                    ApplicationEntity.PENDING_UPSERT -> {
                        val response = apiService.upsertApplication(
                            id = item.postId,
                            request = ApplicationUpsertRequestDto(status = item.status, note = item.note)
                        )
                        if (response.isSuccessful && response.body() != null) {
                            val synced = ApplicationMappers.dtoToEntity(
                                response.body()!!,
                                ApplicationEntity.PENDING_NONE
                            )
                            applicationDao.upsert(synced)
                        } else {
                            allSucceeded = false
                        }
                    }
                    ApplicationEntity.PENDING_DELETE -> {
                        val response = apiService.deleteApplication(item.postId)
                        if (response.isSuccessful || response.code() == 404) {
                            applicationDao.deleteByPostId(item.postId)
                        } else {
                            allSucceeded = false
                        }
                    }
                }
            } catch (_: Exception) {
                allSucceeded = false
            }
        }
        return allSucceeded
    }
}
