package com.placeverify.data.repository

import android.content.Context
import com.placeverify.common.Resource
import com.placeverify.data.local.dao.ApplicationDao
import com.placeverify.data.local.dao.PostDao
import com.placeverify.data.local.entities.ApplicationEntity
import com.placeverify.data.mappers.ApplicationMappers
import com.placeverify.data.mappers.PostMappers
import com.placeverify.data.models.AnalyzeRequestDto
import com.placeverify.data.models.VoteRequestDto
import com.placeverify.data.remote.ApiService
import com.placeverify.domain.models.ApplicationStatus
import com.placeverify.domain.models.Post
import com.placeverify.domain.repository.PostRepository
import com.placeverify.workers.ApplicationSyncScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PostRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val postDao: PostDao,
    private val applicationDao: ApplicationDao,
    @ApplicationContext private val context: Context
) : PostRepository {

    override fun getPosts(
        verdict: String?,
        branch: String?,
        batch: Int?,
        minCgpa: Double?,
        type: String?,
        query: String?,
        bookmarkedOnly: Boolean,
        forceRefresh: Boolean
    ): Flow<Resource<List<Post>>> = flow {
        // 1. Fetch cached data from Room
        val cachedEntities = if (bookmarkedOnly) {
            postDao.getBookmarkedPostsFlow().first()
        } else if (verdict != null && verdict.contains("likely_genuine")) {
            postDao.getVerifiedPostsFlow().first()
        } else {
            postDao.getAllPostsFlow().first()
        }
        val cachedPosts = cachedEntities.map { PostMappers.entityToDomain(it) }

        emit(Resource.Loading(data = cachedPosts))

        // 2. Fetch fresh data from Network
        try {
            val response = apiService.getPosts(
                verdict = verdict,
                branch = branch,
                batch = batch,
                minCgpa = minCgpa,
                type = type,
                query = query,
                bookmarked = if (bookmarkedOnly) true else null
            )

            if (response.isSuccessful && response.body() != null) {
                val dtos = response.body()!!.results
                val entities = dtos.map { PostMappers.postDtoToEntity(it) }

                // Save to Room offline cache
                postDao.insertAll(entities)

                // Read fresh list
                val freshEntities = if (bookmarkedOnly) {
                    postDao.getBookmarkedPostsFlow().first()
                } else if (verdict != null && verdict.contains("likely_genuine")) {
                    postDao.getVerifiedPostsFlow().first()
                } else {
                    postDao.getAllPostsFlow().first()
                }
                emit(Resource.Success(freshEntities.map { PostMappers.entityToDomain(it) }, isOffline = false))
            } else {
                emit(
                    Resource.Error(
                        message = response.errorBody()?.string() ?: "Failed to fetch drives from server.",
                        data = cachedPosts,
                        isOffline = true
                    )
                )
            }
        } catch (e: IOException) {
            // Offline or connection failure - return cached posts with offline banner indicator
            emit(
                Resource.Error(
                    message = "You are currently offline. Showing cached placement drives.",
                    data = cachedPosts,
                    isOffline = true
                )
            )
        } catch (e: Exception) {
            emit(
                Resource.Error(
                    message = e.localizedMessage ?: "An unexpected error occurred.",
                    data = cachedPosts,
                    isOffline = true
                )
            )
        }
    }

    override fun getPostById(id: String, forceRefresh: Boolean): Flow<Resource<Post>> = flow {
        val cached = postDao.getPostById(id)
        if (cached != null) {
            emit(Resource.Loading(PostMappers.entityToDomain(cached)))
        }

        try {
            val response = apiService.getPostById(id)
            if (response.isSuccessful && response.body() != null) {
                val dto = response.body()!!
                val entity = PostMappers.postDtoToEntity(dto)
                postDao.insert(entity)
                emit(Resource.Success(PostMappers.entityToDomain(entity)))
            } else {
                if (cached != null) {
                    emit(Resource.Success(PostMappers.entityToDomain(cached), isOffline = true))
                } else {
                    emit(Resource.Error(response.errorBody()?.string() ?: "Post not found."))
                }
            }
        } catch (e: IOException) {
            if (cached != null) {
                emit(Resource.Success(PostMappers.entityToDomain(cached), isOffline = true))
            } else {
                emit(Resource.Error("Unable to reach server. Please check your internet connection."))
            }
        } catch (e: Exception) {
            if (cached != null) {
                emit(Resource.Success(PostMappers.entityToDomain(cached), isOffline = true))
            } else {
                emit(Resource.Error(e.localizedMessage ?: "Failed to load post details."))
            }
        }
    }

    override suspend fun analyzePost(
        text: String,
        sourceType: String,
        imageHash: String?
    ): Resource<Post> {
        return try {
            val response = apiService.analyzePost(
                AnalyzeRequestDto(
                    text = text,
                    sourceType = sourceType,
                    imageHash = imageHash
                )
            )

            if (response.isSuccessful && response.body() != null) {
                val entity = PostMappers.postDtoToEntity(response.body()!!)
                postDao.insert(entity)
                Resource.Success(PostMappers.entityToDomain(entity))
            } else {
                val err = response.errorBody()?.string() ?: "Analysis failed."
                Resource.Error(err)
            }
        } catch (e: IOException) {
            Resource.Error("Network error. Could not connect to verification server.")
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "An unexpected error occurred during analysis.")
        }
    }

    override suspend fun votePost(postId: String, type: String): Resource<Pair<Int, Int>> {
        return try {
            val response = apiService.votePost(postId, VoteRequestDto(type = type))
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                // Persist exact server counts and user vote in local Room cache
                postDao.updateVoteExact(
                    postId = postId,
                    userVote = body.userVote,
                    confirmCount = body.confirmCount,
                    reportCount = body.reportCount
                )
                Resource.Success(Pair(body.confirmCount, body.reportCount))
            } else if (response.code() == 409) {
                Resource.Error("You have already voted on this drive.")
            } else {
                Resource.Error(response.errorBody()?.string() ?: "Failed to record vote.")
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Network error voting on post.")
        }
    }

    override suspend fun toggleBookmark(postId: String, currentBookmarked: Boolean): Resource<Boolean> {
        val targetState = !currentBookmarked
        // Optimistic update on PostEntity and ApplicationEntity
        postDao.updateBookmark(postId, targetState)
        val cachedPost = postDao.getPostById(postId)?.let { PostMappers.entityToDomain(it) }
        val existingApp = applicationDao.getByPostId(postId)

        if (targetState) {
            if (existingApp == null || existingApp.pendingAction == ApplicationEntity.PENDING_DELETE) {
                if (cachedPost != null) {
                    applicationDao.upsert(
                        ApplicationMappers.postToSavedEntity(
                            post = cachedPost,
                            status = ApplicationStatus.SAVED,
                            pendingAction = ApplicationEntity.PENDING_UPSERT
                        )
                    )
                }
            }
        } else if (existingApp != null) {
            applicationDao.upsert(existingApp.copy(pendingAction = ApplicationEntity.PENDING_DELETE))
        }

        return try {
            val response = if (targetState) {
                apiService.addBookmark(postId)
            } else {
                apiService.removeBookmark(postId)
            }

            if (response.isSuccessful) {
                if (targetState) {
                    applicationDao.getByPostId(postId)?.let {
                        applicationDao.upsert(it.copy(pendingAction = ApplicationEntity.PENDING_NONE))
                    }
                } else {
                    applicationDao.deleteByPostId(postId)
                }
                Resource.Success(targetState)
            } else {
                // Queue offline sync instead of dropping user action on transient 5xx, or rollback on 4xx
                if (response.code() in 400..499) {
                    postDao.updateBookmark(postId, currentBookmarked)
                    if (existingApp != null) applicationDao.upsert(existingApp) else applicationDao.deleteByPostId(postId)
                    Resource.Error("Failed to update bookmark on server.")
                } else {
                    ApplicationSyncScheduler.enqueueSync(context)
                    Resource.Success(targetState, isOffline = true)
                }
            }
        } catch (e: Exception) {
            ApplicationSyncScheduler.enqueueSync(context)
            Resource.Success(targetState, isOffline = true)
        }
    }

    override fun searchCachedPosts(query: String): Flow<List<Post>> {
        return postDao.searchPostsFlow(query).map { entities ->
            entities.map { PostMappers.entityToDomain(it) }
        }
    }
}

