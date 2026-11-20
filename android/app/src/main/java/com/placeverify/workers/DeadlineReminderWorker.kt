package com.placeverify.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.placeverify.MainActivity
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class DeadlineReminderWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        const val KEY_POST_ID = "key_post_id"
        const val KEY_COMPANY = "key_company"
        const val KEY_HOURS_LEFT = "key_hours_left"
        const val CHANNEL_ID = "placeverify_reminders"
        const val CHANNEL_NAME = "Deadline Reminders"
    }

    override suspend fun doWork(): Result {
        val postId = inputData.getString(KEY_POST_ID) ?: return Result.failure()
        val company = inputData.getString(KEY_COMPANY) ?: "Placement Drive"
        val hoursLeft = inputData.getInt(KEY_HOURS_LEFT, 24)

        showNotification(postId, company, hoursLeft)
        return Result.success()
    }

    private fun showNotification(postId: String, company: String, hoursLeft: Int) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminders for approaching placement drive deadlines"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("extra_post_id", postId)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            (postId.hashCode() + hoursLeft),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "⏰ Deadline Approaching: $company"
        val message = "The application deadline for $company is closing in $hoursLeft hours. Review the requirements and submit your application now!"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .build()

        notificationManager.notify((postId.hashCode() + hoursLeft), notification)
    }
}

