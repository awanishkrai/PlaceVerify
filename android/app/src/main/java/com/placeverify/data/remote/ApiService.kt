package com.placeverify.data.remote

import com.placeverify.data.models.AnalyzeRequestDto
import com.placeverify.data.models.ApplicationTrackerDto
import com.placeverify.data.models.ApplicationUpsertRequestDto
import com.placeverify.data.models.BookmarkResponseDto
import com.placeverify.data.models.FCMTokenRequestDto
import com.placeverify.data.models.PaginatedResponse
import com.placeverify.data.models.PostDto
import com.placeverify.data.models.UserProfileDto
import com.placeverify.data.models.VoteRequestDto
import com.placeverify.data.models.VoteResponseDto
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {

    @POST("analyze")
    suspend fun analyzePost(
        @Body request: AnalyzeRequestDto
    ): Response<PostDto>

    @GET("posts")
    suspend fun getPosts(
        @Query("verdict") verdict: String? = null,
        @Query("branch") branch: String? = null,
        @Query("batch") batch: Int? = null,
        @Query("min_cgpa") minCgpa: Double? = null,
        @Query("type") type: String? = null,
        @Query("q") query: String? = null,
        @Query("page") page: Int? = 1,
        @Query("bookmarked") bookmarked: Boolean? = null
    ): Response<PaginatedResponse<PostDto>>

    @GET("posts/{id}")
    suspend fun getPostById(
        @Path("id") id: String
    ): Response<PostDto>

    @POST("posts/{id}/vote")
    suspend fun votePost(
        @Path("id") id: String,
        @Body request: VoteRequestDto
    ): Response<VoteResponseDto>

    @POST("posts/{id}/bookmark")
    suspend fun addBookmark(
        @Path("id") id: String
    ): Response<BookmarkResponseDto>

    @DELETE("posts/{id}/bookmark")
    suspend fun removeBookmark(
        @Path("id") id: String
    ): Response<BookmarkResponseDto>

    @GET("me")
    suspend fun getUserProfile(): Response<UserProfileDto>

    @PUT("me")
    suspend fun updateUserProfile(
        @Body profile: UserProfileDto
    ): Response<UserProfileDto>

    @POST("me/fcm-token")
    suspend fun updateFcmToken(
        @Body request: FCMTokenRequestDto
    ): Response<ResponseBody>

    @GET("me/applications")
    suspend fun getApplications(
        @Query("status") status: String? = null,
        @Query("page") page: Int? = 1
    ): Response<PaginatedResponse<ApplicationTrackerDto>>

    @PUT("posts/{id}/application")
    suspend fun upsertApplication(
        @Path("id") id: String,
        @Body request: ApplicationUpsertRequestDto
    ): Response<ApplicationTrackerDto>

    @DELETE("posts/{id}/application")
    suspend fun deleteApplication(
        @Path("id") id: String
    ): Response<ResponseBody>
}

