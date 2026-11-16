package com.placeverify.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "posts",
    indices = [
        Index(value = ["verdict"]),
        Index(value = ["status"]),
        Index(value = ["isBookmarked"]),
        Index(value = ["createdAt"])
    ]
)
data class PostEntity(
    @PrimaryKey val id: String,
    val rawText: String,
    val sourceType: String,
    val company: String?,
    val role: String?,
    val employmentType: String,
    val ctcOrStipend: String?,
    val location: String?,
    val minCgpa: Double?,
    val batchesJson: String,
    val branchesJson: String,
    val deadline: String?,
    val applyLink: String?,
    val contactEmailsJson: String,
    val contactPhonesJson: String,
    val registrationFeeMentioned: Boolean,
    val summary: String?,
    val confidence: Double,
    val ruleSignalsJson: String,
    val score: Int,
    val verdict: String,
    val reasonsJson: String,
    val advice: String,
    val status: String,
    val simhash: String,
    val isAiFallback: Boolean,
    val createdAt: String,
    val confirmCount: Int,
    val reportCount: Int,
    val userVote: String?,
    val isBookmarked: Boolean,
    val userEligible: Boolean?
)

