package com.placeverify.domain.models

enum class ApplicationStatus(val apiValue: String, val label: String) {
    SAVED("saved", "Saved"),
    APPLIED("applied", "Applied"),
    INTERVIEW("interview", "Interview"),
    OFFER("offer", "Offer"),
    REJECTED("rejected", "Rejected");

    companion object {
        fun fromString(value: String?): ApplicationStatus = when (value?.lowercase()) {
            "saved" -> SAVED
            "applied" -> APPLIED
            "interview" -> INTERVIEW
            "offer" -> OFFER
            "rejected" -> REJECTED
            else -> SAVED
        }
    }
}

data class ApplicationEntry(
    val id: String,
    val postId: String,
    val status: ApplicationStatus,
    val note: String,
    val company: String?,
    val role: String?,
    val deadline: String?,
    val verdict: Verdict,
    val score: Int,
    val updatedAt: String,
    val createdAt: String,
    val pendingSync: Boolean = false
)
