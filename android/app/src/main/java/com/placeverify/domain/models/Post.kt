package com.placeverify.domain.models

enum class Verdict(val label: String) {
    LIKELY_GENUINE("Likely Genuine"),
    UNVERIFIED("Unverified"),
    SUSPICIOUS("Suspicious"),
    LIKELY_SCAM("Likely Scam"),
    OFFICIALLY_VERIFIED("Officially Verified");

    companion object {
        fun fromString(value: String?): Verdict = when (value?.lowercase()) {
            "likely_genuine" -> LIKELY_GENUINE
            "unverified" -> UNVERIFIED
            "suspicious" -> SUSPICIOUS
            "likely_scam" -> LIKELY_SCAM
            "officially_verified" -> OFFICIALLY_VERIFIED
            else -> UNVERIFIED
        }
    }
}

enum class PostStatus {
    PENDING,
    VERIFIED,
    SCAM,
    EXPIRED;

    companion object {
        fun fromString(value: String?): PostStatus = when (value?.lowercase()) {
            "pending" -> PENDING
            "verified" -> VERIFIED
            "scam" -> SCAM
            "expired" -> EXPIRED
            else -> PENDING
        }
    }
}

enum class EmploymentType(val label: String) {
    INTERN("Internship"),
    FULL_TIME("Full Time"),
    BOTH("Intern + Full Time"),
    UNKNOWN("Placement Drive");

    companion object {
        fun fromString(value: String?): EmploymentType = when (value?.lowercase()) {
            "intern" -> INTERN
            "full_time" -> FULL_TIME
            "both" -> BOTH
            else -> UNKNOWN
        }
    }
}

data class Eligibility(
    val minCgpa: Double?,
    val batches: List<Int>?,
    val branches: List<String>?
)

data class ExtractedDetails(
    val company: String?,
    val role: String?,
    val employmentType: EmploymentType,
    val ctcOrStipend: String?,
    val location: String?,
    val eligibility: Eligibility?,
    val deadline: String?,
    val applyLink: String?,
    val contactEmails: List<String>,
    val contactPhones: List<String>,
    val registrationFeeMentioned: Boolean,
    val summary: String?,
    val confidence: Double
)

data class RuleSignal(
    val code: String,
    val name: String,
    val scoreImpact: Int,
    val description: String,
    val triggered: Boolean,
    val isStrongNegative: Boolean
)

data class Post(
    val id: String,
    val rawText: String,
    val sourceType: String,
    val extracted: ExtractedDetails,
    val ruleSignals: List<RuleSignal>,
    val score: Int,
    val verdict: Verdict,
    val reasons: List<String>,
    val advice: String,
    val status: PostStatus,
    val simhash: String,
    val deadline: String?,
    val isAiFallback: Boolean,
    val createdAt: String,
    val confirmCount: Int,
    val reportCount: Int,
    val userVote: String?,
    val isBookmarked: Boolean,
    val userEligible: Boolean?
)

data class UserProfile(
    val id: String,
    val firebaseUid: String,
    val email: String,
    val branch: String,
    val batch: Int?,
    val cgpa: Double?,
    val skills: List<String>,
    val isModerator: Boolean,
    val notifyNewDrives: Boolean = true,
    val fcmToken: String
)

