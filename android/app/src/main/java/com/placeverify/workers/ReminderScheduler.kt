package com.placeverify.workers

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

object ReminderScheduler {

    fun scheduleDeadlineReminder(
        context: Context,
        postId: String,
        company: String,
        deadlineIso: String
    ) {
        val deadlineMillis = parseIsoDate(deadlineIso) ?: return
        val currentMillis = System.currentTimeMillis()

        // 24 hours before
        val delay24h = (deadlineMillis - TimeUnit.HOURS.toMillis(24)) - currentMillis
        if (delay24h > 0) {
            val data24 = Data.Builder()
                .putString(DeadlineReminderWorker.KEY_POST_ID, postId)
                .putString(DeadlineReminderWorker.KEY_COMPANY, company)
                .putInt(DeadlineReminderWorker.KEY_HOURS_LEFT, 24)
                .build()

            val work24 = OneTimeWorkRequestBuilder<DeadlineReminderWorker>()
                .setInitialDelay(delay24h, TimeUnit.MILLISECONDS)
                .setInputData(data24)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "reminder_24h_$postId",
                ExistingWorkPolicy.REPLACE,
                work24
            )
        }

        // 3 hours before
        val delay3h = (deadlineMillis - TimeUnit.HOURS.toMillis(3)) - currentMillis
        if (delay3h > 0) {
            val data3 = Data.Builder()
                .putString(DeadlineReminderWorker.KEY_POST_ID, postId)
                .putString(DeadlineReminderWorker.KEY_COMPANY, company)
                .putInt(DeadlineReminderWorker.KEY_HOURS_LEFT, 3)
                .build()

            val work3 = OneTimeWorkRequestBuilder<DeadlineReminderWorker>()
                .setInitialDelay(delay3h, TimeUnit.MILLISECONDS)
                .setInputData(data3)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "reminder_3h_$postId",
                ExistingWorkPolicy.REPLACE,
                work3
            )
        }
    }

    private fun parseIsoDate(iso: String): Long? {
        val formats = listOf(
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US),
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US),
            SimpleDateFormat("yyyy-MM-dd", Locale.US)
        )
        for (format in formats) {
            try {
                return format.parse(iso)?.time
            } catch (_: Exception) {}
        }
        return null
    }
}

