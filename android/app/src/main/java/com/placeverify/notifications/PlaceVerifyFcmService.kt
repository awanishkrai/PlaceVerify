package com.placeverify.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.placeverify.MainActivity
import com.placeverify.R
import com.placeverify.domain.repository.UserRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PlaceVerifyFcmService : FirebaseMessagingService() {

    @Inject
    lateinit var userRepository: UserRepository

    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.IO + job)

    companion object {
        const val CHANNEL_ID = "placeverify_alerts"
        const val CHANNEL_NAME = "Placement Alerts"
        const val CHANNEL_VERIFIED_DRIVES = "placeverify_new_verified_drives"
        const val EXTRA_POST_ID = "extra_post_id"
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        scope.launch {
            val prefs = userRepository.getPreferences().first()
            if (!prefs.authToken.isNullOrBlank()) {
                userRepository.updateFcmToken(token)
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "PlaceVerify Update"
        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "New campus placement notice verified."
        val postId = remoteMessage.data["post_id"]
        val type = remoteMessage.data["type"]

        val isVerifiedDriveAlert = type == "verified_drive" || !postId.isNullOrBlank()
        sendNotification(title, body, postId, isVerifiedDriveAlert)
    }

    private fun sendNotification(
        title: String,
        body: String,
        postId: String?,
        isVerifiedDriveAlert: Boolean
    ) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channelId = if (isVerifiedDriveAlert) CHANNEL_VERIFIED_DRIVES else CHANNEL_ID
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (isVerifiedDriveAlert) {
                val verifiedChannel = NotificationChannel(
                    CHANNEL_VERIFIED_DRIVES,
                    getString(R.string.channel_verified_drives_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = getString(R.string.channel_verified_drives_desc)
                    enableLights(true)
                    enableVibration(true)
                }
                notificationManager.createNotificationChannel(verifiedChannel)
            } else {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts for verified placement drives and application reminders"
                    enableLights(true)
                    enableVibration(true)
                }
                notificationManager.createNotificationChannel(channel)
            }
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!postId.isNullOrBlank()) {
                putExtra(EXTRA_POST_ID, postId)
            }
        }

        val requestCode = postId?.hashCode() ?: System.currentTimeMillis().toInt()
        val pendingIntent = PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .build()

        notificationManager.notify(requestCode, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        job.cancel()
    }
}
