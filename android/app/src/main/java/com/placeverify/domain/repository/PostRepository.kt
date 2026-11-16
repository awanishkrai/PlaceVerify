package com.placeverify.domain.repository

import com.placeverify.common.Resource
import com.placeverify.domain.models.Post
import kotlinx.coroutines.flow.Flow

interface PostRepository {

    fun getPosts(
        verdict: String? = null,
        branch: String? = null,
        batch: Int? = null,
        minCgpa: Double? = null,
        type: String? = null,
        query: String? = null,
        bookmarkedOnly: Boolean = false,
        forceRefresh: Boolean = false
    ): Flow<Resource<List<Post>>>

    fun getPostById(id: String, forceRefresh: Boolean = false): Flow<Resource<Post>>

    suspend fun analyzePost(
        text: String,
        sourceType: String,
        imageHash: String? = null
    ): Resource<Post>

    suspend fun votePost(
        postId: String,
        type: String
    ): Resource<Pair<Int, Int>>

    suspend fun toggleBookmark(
        postId: String,
        currentBookmarked: Boolean
    ): Resource<Boolean>

    fun searchCachedPosts(query: String): Flow<List<Post>>
}

