package com.placeverify.data.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class EligibilityDto(
    @Json(name = "min_cgpa") val minCgpa: Double? = null,
    @Json(name = "batches") val batches: List<Int>? = null,
    @Json(name = "branches") val branches: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class ExtractedDto(
    @Json(name = "company") val company: String? = null,
    @Json(name = "role") val role: String? = null,
    @Json(name = "employment_type") val employmentType: String? = "unknown",
    @Json(name = "ctc_or_stipend") val ctcOrStipend: String? = null,
    @Json(name = "location") val location: String? = null,
    @Json(name = "eligibility") val eligibility: EligibilityDto? = null,
    @Json(name = "deadline") val deadline: String? = null,
    @Json(name = "apply_link") val applyLink: String? = null,
    @Json(name = "contact_emails") val contactEmails: List<String>? = emptyList(),
    @Json(name = "contact_phones") val contactPhones: List<String>? = emptyList(),
    @Json(name = "registration_fee_mentioned") val registrationFeeMentioned: Boolean? = false,
    @Json(name = "summary") val summary: String? = null,
    @Json(name = "confidence") val confidence: Double? = 0.0
)

@JsonClass(generateAdapter = true)
data class RuleSignalDto(
    @Json(name = "code") val code: String,
    @Json(name = "name") val name: String,
    @Json(name = "score_impact") val scoreImpact: Int,
    @Json(name = "description") val description: String,
    @Json(name = "triggered") val triggered: Boolean,
    @Json(name = "is_strong_negative") val isStrongNegative: Boolean? = false
)

@JsonClass(generateAdapter = true)
data class PostDto(
    @Json(name = "id") val id: String,
    @Json(name = "raw_text") val rawText: String? = null,
    @Json(name = "source_type") val sourceType: String? = "paste",
    @Json(name = "extracted") val extracted: ExtractedDto,
    @Json(name = "rule_signals") val ruleSignals: List<RuleSignalDto>? = emptyList(),
    @Json(name = "score") val score: Int,
    @Json(name = "verdict") val verdict: String,
    @Json(name = "reasons") val reasons: List<String>? = emptyList(),
    @Json(name = "advice") val advice: String? = null,
    @Json(name = "status") val status: String,
    @Json(name = "simhash") val simhash: String? = null,
    @Json(name = "deadline") val deadline: String? = null,
    @Json(name = "is_ai_fallback") val isAiFallback: Boolean? = false,
    @Json(name = "created_at") val createdAt: String,
    @Json(name = "confirm_count") val confirmCount: Int? = 0,
    @Json(name = "report_count") val reportCount: Int? = 0,
    @Json(name = "user_vote") val userVote: String? = null,
    @Json(name = "is_bookmarked") val isBookmarked: Boolean? = false,
    @Json(name = "user_eligible") val userEligible: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class PaginatedResponse<T>(
    @Json(name = "count") val count: Int,
    @Json(name = "next") val next: String?,
    @Json(name = "previous") val previous: String?,
    @Json(name = "current_page") val currentPage: Int,
    @Json(name = "total_pages") val totalPages: Int,
    @Json(name = "results") val results: List<T>
)

@JsonClass(generateAdapter = true)
data class AnalyzeRequestDto(
    @Json(name = "text") val text: String,
    @Json(name = "source_type") val sourceType: String = "paste",
    @Json(name = "image_hash") val imageHash: String? = null
)

@JsonClass(generateAdapter = true)
data class VoteRequestDto(
    @Json(name = "type") val type: String
)

@JsonClass(generateAdapter = true)
data class VoteResponseDto(
    @Json(name = "user_vote") val userVote: String,
    @Json(name = "confirm_count") val confirmCount: Int,
    @Json(name = "report_count") val reportCount: Int
)

@JsonClass(generateAdapter = true)
data class BookmarkResponseDto(
    @Json(name = "is_bookmarked") val isBookmarked: Boolean
)

@JsonClass(generateAdapter = true)
data class UserProfileDto(
    @Json(name = "id") val id: String? = null,
    @Json(name = "firebase_uid") val firebaseUid: String? = null,
    @Json(name = "email") val email: String? = null,
    @Json(name = "branch") val branch: String = "",
    @Json(name = "batch") val batch: Int? = null,
    @Json(name = "cgpa") val cgpa: Double? = null,
    @Json(name = "skills") val skills: List<String> = emptyList(),
    @Json(name = "is_moderator") val isModerator: Boolean = false,
    @Json(name = "notify_new_drives") val notifyNewDrives: Boolean = true,
    @Json(name = "fcm_token") val fcmToken: String = ""
)

@JsonClass(generateAdapter = true)
data class FCMTokenRequestDto(
    @Json(name = "fcm_token") val fcmToken: String
)

@JsonClass(generateAdapter = true)
data class ErrorDetailDto(
    @Json(name = "code") val code: String,
    @Json(name = "message") val message: String
)

@JsonClass(generateAdapter = true)
data class ErrorResponseDto(
    @Json(name = "error") val error: ErrorDetailDto
)

@JsonClass(generateAdapter = true)
data class ApplicationPostSummaryDto(
    @Json(name = "id") val id: String,
    @Json(name = "company") val company: String? = null,
    @Json(name = "role") val role: String? = null,
    @Json(name = "deadline") val deadline: String? = null,
    @Json(name = "verdict") val verdict: String = "unverified",
    @Json(name = "score") val score: Int = 50
)

@JsonClass(generateAdapter = true)
data class ApplicationTrackerDto(
    @Json(name = "id") val id: String,
    @Json(name = "post_id") val postId: String,
    @Json(name = "status") val status: String,
    @Json(name = "note") val note: String = "",
    @Json(name = "updated_at") val updatedAt: String,
    @Json(name = "created_at") val createdAt: String,
    @Json(name = "post_summary") val postSummary: ApplicationPostSummaryDto
)

@JsonClass(generateAdapter = true)
data class ApplicationUpsertRequestDto(
    @Json(name = "status") val status: String,
    @Json(name = "note") val note: String = ""
)

