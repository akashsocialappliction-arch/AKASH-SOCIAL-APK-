package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.NotifType
import com.example.model.NotificationItem

/**
 * Handles Android Notification Channels, permission checks, lock-screen privacy,
 * and posting system-tray alerts for AKASH SOCIAL.
 */
object NotificationHelper {

    const val CHANNEL_SOCIAL = "channel_social_fans"
    const val CHANNEL_ENGAGEMENT = "channel_likes_comments"
    const val CHANNEL_TASKS_REWARDS = "channel_tasks_rewards"
    const val CHANNEL_LIVE = "channel_live_streams"
    const val CHANNEL_SYSTEM = "channel_system_updates"
    const val CHANNEL_MESSAGES = "channel_messages"
    const val CHANNEL_CALLS = "channel_calls"

    fun initNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            val channels = listOf(
                NotificationChannel(
                    CHANNEL_SOCIAL,
                    "Fans & Connections",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when someone becomes your fan or mutual friend"
                    lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
                },
                NotificationChannel(
                    CHANNEL_ENGAGEMENT,
                    "Likes & Comments",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when your posts, reels, or stories receive likes and comments"
                    lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
                },
                NotificationChannel(
                    CHANNEL_TASKS_REWARDS,
                    "Tasks & Premium Rewards",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts for daily task completion, streak milestones, and Premium trial rewards"
                    lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
                },
                NotificationChannel(
                    CHANNEL_LIVE,
                    "Live Streams",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when creators you follow start a live broadcast"
                    lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
                },
                NotificationChannel(
                    CHANNEL_MESSAGES,
                    "Direct & Group Messages",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts for new private messages and group conversations"
                    lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_CALLS,
                    "Voice & Video Calls",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts for incoming and missed voice/video calls"
                    lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_SYSTEM,
                    "System Announcements",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Official AKASH SOCIAL release manifests and security updates"
                    lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
                }
            )

            channels.forEach { manager.createNotificationChannel(it) }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun postSystemNotification(context: Context, notif: NotificationItem) {
        if (!hasNotificationPermission(context)) {
            // Permission denied or not granted — respect user preference; in-app feed still receives notification
            return
        }

        val channelId = when (notif.type) {
            NotifType.FAN_GAINED, NotifType.FRIEND_CONNECTED -> CHANNEL_SOCIAL
            NotifType.LIKE, NotifType.COMMENT, NotifType.COMMENT_REPLY, NotifType.MENTION,
            NotifType.TAG_POST, NotifType.TAG_REEL, NotifType.TAG_STORY, NotifType.TAG_RESHARE -> CHANNEL_ENGAGEMENT
            NotifType.TASK_REWARD, NotifType.VIP_STAR, NotifType.REACH_MILESTONE,
            NotifType.STORY_MILESTONE, NotifType.REEL_MILESTONE, NotifType.STREAK_MILESTONE -> CHANNEL_TASKS_REWARDS
            NotifType.LIVE_STARTED -> CHANNEL_LIVE
            NotifType.DIRECT_MESSAGE, NotifType.GROUP_MESSAGE -> CHANNEL_MESSAGES
            NotifType.INCOMING_CALL, NotifType.CALL_MISSED -> CHANNEL_CALLS
            NotifType.SYSTEM_ANNOUNCEMENT, NotifType.SECURITY_ALERT -> CHANNEL_SYSTEM
            else -> CHANNEL_SOCIAL
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("notification_id", notif.id)
            putExtra("notification_type", notif.type.name)
            notif.postId?.let { putExtra("target_post_id", it) }
            notif.liveId?.let { putExtra("target_live_id", it) }
            notif.actorUser?.id?.let { putExtra("target_user_id", it) }
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notif.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(notif.title)
            .setContentText(notif.description)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notif.description))
            .setPriority(
                if (notif.type == NotifType.SYSTEM_ANNOUNCEMENT) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify(notif.id.hashCode(), builder.build())
        } catch (_: SecurityException) {
            // Ignored if permission was revoked concurrently
        }
    }
}
