package com.placeverify.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "applications",
    indices = [
        Index(value = ["postId"], unique = true),
        Index(value = ["status"])
    ]
)
data class ApplicationEntity(
    @PrimaryKey val postId: String,
    val id: String,
    val status: String,
    val note: String,
    val company: String?,
    val role: String?,
    val deadline: String?,
    val verdict: String,
    val score: Int,
    val updatedAt: String,
    val createdAt: String,
    val pendingAction: String = PENDING_NONE
) {
    companion object {
        const val PENDING_NONE = "NONE"
        const val PENDING_UPSERT = "UPSERT"
        const val PENDING_DELETE = "DELETE"
    }
}
