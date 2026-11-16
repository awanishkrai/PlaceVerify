package com.placeverify.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.placeverify.data.local.entities.PostEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PostDao {

    @Query("SELECT * FROM posts ORDER BY createdAt DESC")
    fun getAllPostsFlow(): Flow<List<PostEntity>>

    @Query("SELECT * FROM posts WHERE verdict IN ('officially_verified', 'likely_genuine') ORDER BY createdAt DESC")
    fun getVerifiedPostsFlow(): Flow<List<PostEntity>>

    @Query("SELECT * FROM posts WHERE isBookmarked = 1 ORDER BY createdAt DESC")
    fun getBookmarkedPostsFlow(): Flow<List<PostEntity>>

    @Query("SELECT * FROM posts WHERE id = :id LIMIT 1")
    fun getPostByIdFlow(id: String): Flow<PostEntity?>

    @Query("SELECT * FROM posts WHERE id = :id LIMIT 1")
    suspend fun getPostById(id: String): PostEntity?

    @Query(
        """
        SELECT * FROM posts 
        WHERE company LIKE '%' || :query || '%' 
           OR role LIKE '%' || :query || '%' 
           OR rawText LIKE '%' || :query || '%'
        ORDER BY createdAt DESC
        """
    )
    fun searchPostsFlow(query: String): Flow<List<PostEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(posts: List<PostEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(post: PostEntity)

    @Query("UPDATE posts SET isBookmarked = :isBookmarked WHERE id = :postId")
    suspend fun updateBookmark(postId: String, isBookmarked: Boolean)

    @Query(
        """
        UPDATE posts 
        SET userVote = :userVote, 
            confirmCount = :confirmCount, 
            reportCount = :reportCount 
        WHERE id = :postId
        """
    )
    suspend fun updateVoteExact(
        postId: String,
        userVote: String?,
        confirmCount: Int,
        reportCount: Int
    )

    @Query("DELETE FROM posts WHERE id = :postId")
    suspend fun deleteById(postId: String)

    @Query("DELETE FROM posts")
    suspend fun clearAll()
}

