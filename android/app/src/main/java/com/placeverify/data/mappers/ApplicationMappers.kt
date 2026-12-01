package com.placeverify.data.mappers

import com.placeverify.data.local.entities.ApplicationEntity
import com.placeverify.data.models.ApplicationTrackerDto
import com.placeverify.domain.models.ApplicationEntry
import com.placeverify.domain.models.ApplicationStatus
import com.placeverify.domain.models.Post
import com.placeverify.domain.models.Verdict
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object ApplicationMappers {

    fun currentIsoUtc(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }

    fun dtoToEntity(
        dto: ApplicationTrackerDto,
        pendingAction: String = ApplicationEntity.PENDING_NONE
    ): ApplicationEntity {
        return ApplicationEntity(
            postId = dto.postId,
            id = dto.id,
            status = dto.status,
            note = dto.note,
            company = dto.postSummary.company,
            role = dto.postSummary.role,
            deadline = dto.postSummary.deadline,
            verdict = dto.postSummary.verdict,
            score = dto.postSummary.score,
            updatedAt = dto.updatedAt,
            createdAt = dto.createdAt,
            pendingAction = pendingAction
        )
    }

    fun entityToDomain(entity: ApplicationEntity): ApplicationEntry {
        return ApplicationEntry(
            id = entity.id,
            postId = entity.postId,
            status = ApplicationStatus.fromString(entity.status),
            note = entity.note,
            company = entity.company,
            role = entity.role,
            deadline = entity.deadline,
            verdict = Verdict.fromString(entity.verdict),
            score = entity.score,
            updatedAt = entity.updatedAt,
            createdAt = entity.createdAt,
            pendingSync = entity.pendingAction != ApplicationEntity.PENDING_NONE
        )
    }

    fun postToSavedEntity(
        post: Post,
        status: ApplicationStatus = ApplicationStatus.SAVED,
        note: String = "",
        pendingAction: String = ApplicationEntity.PENDING_NONE,
        nowIso: String = currentIsoUtc()
    ): ApplicationEntity {
        return ApplicationEntity(
            postId = post.id,
            id = post.id,
            status = status.apiValue,
            note = note,
            company = post.extracted.company,
            role = post.extracted.role,
            deadline = post.deadline ?: post.extracted.deadline,
            verdict = post.verdict.name.lowercase(),
            score = post.score,
            updatedAt = nowIso,
            createdAt = post.createdAt.ifBlank { nowIso },
            pendingAction = pendingAction
        )
    }
}
