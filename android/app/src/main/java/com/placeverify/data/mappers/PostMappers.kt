package com.placeverify.data.mappers

import com.placeverify.data.local.entities.PostEntity
import com.placeverify.data.models.EligibilityDto
import com.placeverify.data.models.ExtractedDto
import com.placeverify.data.models.PostDto
import com.placeverify.data.models.RuleSignalDto
import com.placeverify.data.models.UserProfileDto
import com.placeverify.domain.models.Eligibility
import com.placeverify.domain.models.EmploymentType
import com.placeverify.domain.models.ExtractedDetails
import com.placeverify.domain.models.Post
import com.placeverify.domain.models.PostStatus
import com.placeverify.domain.models.RuleSignal
import com.placeverify.domain.models.UserProfile
import com.placeverify.domain.models.Verdict
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object PostMappers {
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val ruleSignalsListType = Types.newParameterizedType(List::class.java, RuleSignalDto::class.java)
    private val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
    private val intListType = Types.newParameterizedType(List::class.java, Integer::class.java)

    fun postDtoToEntity(dto: PostDto): PostEntity {
        val ext = dto.extracted
        val elig = ext.eligibility

        val batchesStr = moshi.adapter<List<Int>>(intListType).toJson(elig?.batches ?: emptyList())
        val branchesStr = moshi.adapter<List<String>>(stringListType).toJson(elig?.branches ?: emptyList())
        val emailsStr = moshi.adapter<List<String>>(stringListType).toJson(ext.contactEmails ?: emptyList())
        val phonesStr = moshi.adapter<List<String>>(stringListType).toJson(ext.contactPhones ?: emptyList())
        val signalsStr = moshi.adapter<List<RuleSignalDto>>(ruleSignalsListType).toJson(dto.ruleSignals ?: emptyList())
        val reasonsStr = moshi.adapter<List<String>>(stringListType).toJson(dto.reasons ?: emptyList())

        return PostEntity(
            id = dto.id,
            rawText = dto.rawText ?: "",
            sourceType = dto.sourceType ?: "paste",
            company = ext.company,
            role = ext.role,
            employmentType = ext.employmentType ?: "unknown",
            ctcOrStipend = ext.ctcOrStipend,
            location = ext.location,
            minCgpa = elig?.minCgpa,
            batchesJson = batchesStr,
            branchesJson = branchesStr,
            deadline = dto.deadline ?: ext.deadline,
            applyLink = ext.applyLink,
            contactEmailsJson = emailsStr,
            contactPhonesJson = phonesStr,
            registrationFeeMentioned = ext.registrationFeeMentioned ?: false,
            summary = ext.summary,
            confidence = ext.confidence ?: 0.0,
            ruleSignalsJson = signalsStr,
            score = dto.score,
            verdict = dto.verdict,
            reasonsJson = reasonsStr,
            advice = dto.advice ?: "",
            status = dto.status,
            simhash = dto.simhash ?: "",
            isAiFallback = dto.isAiFallback ?: false,
            createdAt = dto.createdAt,
            confirmCount = dto.confirmCount ?: 0,
            reportCount = dto.reportCount ?: 0,
            userVote = dto.userVote,
            isBookmarked = dto.isBookmarked ?: false,
            userEligible = dto.userEligible
        )
    }

    fun entityToDomain(entity: PostEntity): Post {
        val batches: List<Int> = try {
            moshi.adapter<List<Int>>(intListType).fromJson(entity.batchesJson) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }

        val branches: List<String> = try {
            moshi.adapter<List<String>>(stringListType).fromJson(entity.branchesJson) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }

        val emails: List<String> = try {
            moshi.adapter<List<String>>(stringListType).fromJson(entity.contactEmailsJson) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }

        val phones: List<String> = try {
            moshi.adapter<List<String>>(stringListType).fromJson(entity.contactPhonesJson) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }

        val signalsDto: List<RuleSignalDto> = try {
            moshi.adapter<List<RuleSignalDto>>(ruleSignalsListType).fromJson(entity.ruleSignalsJson) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }

        val reasons: List<String> = try {
            moshi.adapter<List<String>>(stringListType).fromJson(entity.reasonsJson) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }

        val signals = signalsDto.map {
            RuleSignal(
                code = it.code,
                name = it.name,
                scoreImpact = it.scoreImpact,
                description = it.description,
                triggered = it.triggered,
                isStrongNegative = it.isStrongNegative ?: false
            )
        }

        val eligibility = Eligibility(
            minCgpa = entity.minCgpa,
            batches = if (batches.isEmpty()) null else batches,
            branches = if (branches.isEmpty()) null else branches
        )

        val extracted = ExtractedDetails(
            company = entity.company,
            role = entity.role,
            employmentType = EmploymentType.fromString(entity.employmentType),
            ctcOrStipend = entity.ctcOrStipend,
            location = entity.location,
            eligibility = eligibility,
            deadline = entity.deadline,
            applyLink = entity.applyLink,
            contactEmails = emails,
            contactPhones = phones,
            registrationFeeMentioned = entity.registrationFeeMentioned,
            summary = entity.summary,
            confidence = entity.confidence
        )

        return Post(
            id = entity.id,
            rawText = entity.rawText,
            sourceType = entity.sourceType,
            extracted = extracted,
            ruleSignals = signals,
            score = entity.score,
            verdict = Verdict.fromString(entity.verdict),
            reasons = reasons,
            advice = entity.advice,
            status = PostStatus.fromString(entity.status),
            simhash = entity.simhash,
            deadline = entity.deadline,
            isAiFallback = entity.isAiFallback,
            createdAt = entity.createdAt,
            confirmCount = entity.confirmCount,
            reportCount = entity.reportCount,
            userVote = entity.userVote,
            isBookmarked = entity.isBookmarked,
            userEligible = entity.userEligible
        )
    }

    fun dtoToDomain(dto: PostDto): Post {
        return entityToDomain(postDtoToEntity(dto))
    }

    fun userProfileDtoToDomain(dto: UserProfileDto): UserProfile {
        return UserProfile(
            id = dto.id ?: "",
            firebaseUid = dto.firebaseUid ?: "",
            email = dto.email ?: "",
            branch = dto.branch,
            batch = dto.batch,
            cgpa = dto.cgpa,
            skills = dto.skills,
            isModerator = dto.isModerator,
            notifyNewDrives = dto.notifyNewDrives,
            fcmToken = dto.fcmToken
        )
    }

    fun userProfileDomainToDto(domain: UserProfile): UserProfileDto {
        return UserProfileDto(
            id = domain.id,
            firebaseUid = domain.firebaseUid,
            email = domain.email,
            branch = domain.branch,
            batch = domain.batch,
            cgpa = domain.cgpa,
            skills = domain.skills,
            isModerator = domain.isModerator,
            notifyNewDrives = domain.notifyNewDrives,
            fcmToken = domain.fcmToken
        )
    }
}

